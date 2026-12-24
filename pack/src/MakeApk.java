import com.android.apksig.ApkSigner;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.security.cert.X509Certificate;
import java.text.Normalizer;
import java.util.*;
import java.util.function.UnaryOperator;
import java.util.regex.*;
import java.util.stream.Stream;
import java.util.zip.*;

/** Makes an OUYA APK from an RPG Maker MV web export: puts it in template.apk, sets the name, signs. */
public class MakeApk {
    static final Set<String> STORED = new HashSet<>(Arrays.asList(
            "png", "jpg", "jpeg", "gif", "webp", "ogg", "m4a", "mp3", "mp4", "webm", "rpgmvp", "rpgmvm", "rpgmvo", "arsc"));

    static class Problem extends Exception { Problem(String m) { super(m); } }

    public static void main(String[] a) {
        try {
            Path home = Paths.get(a[1]).toAbsolutePath().normalize();
            intro(home);
            while (a[0].isEmpty() && !Files.exists(home.resolve("www/index.html"))) {
                String missing = "No game found: the www folder is missing in\n  " + home;
                if (KEYBOARD == null) throw new Problem(missing + "\nAdd it, then run make-apk again.");
                System.out.println("\n" + missing + "\nIn RPG Maker MV: File > Deployment > Web browsers, then copy the www folder it creates there.");
                read("Press Enter when it is done (or close this window to stop)... ");
            }
            System.out.println("\nDone! Your signed APK:\n  " + make(a[0].isEmpty() ? home : Paths.get(a[0]).toAbsolutePath(), home)
                    + "\nCopy it to the OUYA and open it there, or:\n  adb connect <ouya-ip>:5555\n  adb install -r \"<the APK>\"");
        } catch (Problem e) {
            System.err.println("\n[ERROR] " + e.getMessage());
            System.exit(1);
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(2);
        }
    }

    static void intro(Path home) {
        System.out.println(String.join("\n",
            "============================================================",
            "  RPG Maker MV -> OUYA : makes a signed APK of your game",
            "============================================================",
            "Put your files next to make-apk, in:",
            "  " + home,
            "",
            "  www          NEEDED. The folder made by RPG Maker MV",
            "               (File > Deployment > Web browsers)",
            "  banner.png   big picture of the game in the OUYA menu, 732x412",
            "               Without it: a plain \"MV\" picture",
            "  icon.png     small icon, square, 192x192",
            "               Without it: the project's own icon",
            "",
            "Then answer 4 short questions. The answers are already filled in:",
            "if you are not sure, just press Enter.",
            "============================================================"));
    }

    //---------------------------------------------------------------- questions

    /** The player's keyboard; null when nobody is there to answer (script): the proposed answers are used. */
    static final BufferedReader KEYBOARD = System.console() != null ? new BufferedReader(System.console().reader())
            : System.getenv("MVOUYA_ASK") != null ? new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8)) : null;

    static String read(String prompt) throws Exception {
        System.out.print(prompt);
        System.out.flush();
        String s = KEYBOARD.readLine();
        if (s == null) throw new Problem("Stopped: no answer.");
        return s.trim();
    }

    interface Check { /** What is wrong with this answer, or null. */ String error(String answer) throws Exception; }

    /** Asks until the answer is right. Enter alone takes the proposed one. */
    static String ask(String title, String help, String proposed, Check check) throws Exception {
        if (KEYBOARD == null) {
            String error = check.error(proposed);
            if (error != null) throw new Problem(title + ": " + error);
            return proposed;
        }
        System.out.println("\n" + title + "\n  " + help.replace("\n", "\n  "));
        while (true) {
            String s = read("  Enter = [" + proposed + "]  or type another: ");
            if (s.isEmpty()) s = proposed;
            // the console of older Windows versions loses accented letters
            String error = s.indexOf('\0') >= 0 || s.indexOf('\uFFFD') >= 0
                    ? "this window cannot read accented letters. Type it without accents, or set it as the game title\n  in RPG Maker (Database > System) and export again." : check.error(s);
            if (error == null) return s;
            System.out.println("  Not possible: " + error);
        }
    }

    static boolean yes(String question) throws Exception {
        while (true) {
            String s = read(question + " (y/n): ").toLowerCase(Locale.ROOT);
            if (s.equals("y") || s.equals("yes")) return true;
            if (s.equals("n") || s.equals("no")) return false;
        }
    }

    static Properties load(Path f) throws IOException {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(f)) { p.load(r); }
        return p;
    }

    /** What was answered the last time for this game (settings/, one file per game), or an empty list. */
    static Properties lastTime(Path home, String title) throws Exception {
        List<Properties> games = new ArrayList<>();
        Path dir = home.resolve("settings");
        if (Files.isDirectory(dir)) try (Stream<Path> s = Files.list(dir)) {
            for (Path f : (Iterable<Path>) s.filter(f -> f.toString().endsWith(".properties"))
                    .sorted(Comparator.comparingLong((Path f) -> -f.toFile().lastModified()))::iterator) games.add(load(f));
        }
        for (Properties g : games) if (title.equals(g.getProperty("title"))) return g;
        if (games.isEmpty() || KEYBOARD == null) return new Properties();
        System.out.println("\nTHIS GAME IS NEW HERE: \"" + title + "\"\n  Is it a new game, or a new title for a game you already made?\n    Enter = a new game");
        for (int i = 0; i < games.size(); i++) System.out.println("    " + (i + 1) + " = an update of \"" + games.get(i).getProperty("appName") + "\"");
        while (true) {
            String s = read("  Your choice: ");
            if (s.isEmpty()) return new Properties();
            if (s.matches("[1-9][0-9]{0,3}") && Integer.parseInt(s) <= games.size()) return games.get(Integer.parseInt(s) - 1);
        }
    }

    /** 1.0 -> 1.1, 2.9 -> 2.10 */
    static String next(String version) {
        Matcher m = Pattern.compile("^(.*?)([0-9]{1,8})$").matcher(version);
        return m.find() ? m.group(1) + (Integer.parseInt(m.group(2)) + 1) : version;
    }

    static String defaultId(String title) {
        String s = Normalizer.normalize(title, Normalizer.Form.NFD).replaceAll("[^A-Za-z0-9]", "").toLowerCase(Locale.ROOT);
        return "com.mvouya.g" + (s.isEmpty() ? "ame" + Integer.toHexString(title.hashCode()) : s.substring(0, Math.min(60, s.length())));
    }

    static String idError(String id) {
        if (id.length() > 100) return "100 characters at most.";
        return id.matches("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+") ? null
                : "use words joined by dots, each starting with a letter, without spaces or accents.\n  Example: com.mystudio.mygame";
    }

    static Properties settings(Path export, Path www, Path home) throws Exception {
        String title = title(www);
        Properties last = lastTime(home, title);
        boolean update = last.containsKey("versionCode");
        // game.properties, filled in by hand: the way of the older packs, still read for a game never made with this one
        Path old = update ? null : Stream.of(export, www).map(d -> d.resolve("game.properties")).filter(Files::exists)
                .filter(f -> !f.getParent().equals(home) || !Files.isDirectory(home.resolve("settings"))).findFirst().orElse(null);
        if (old != null) last = load(old);
        String oldId = last.getProperty("packageId", defaultId(title)).trim();
        final String known = update ? oldId : null;
        int lastBuild = 0;
        try { if (update) lastBuild = Integer.parseInt(last.getProperty("versionCode").trim()); } catch (NumberFormatException e) { update = false; }
        final int least = Math.max(1, lastBuild);

        if (update) System.out.println("\nWELCOME BACK! Last APK of \"" + last.getProperty("appName") + "\": version " + last.getProperty("versionName") + ", build " + lastBuild
                + ".\nThe answers for an update are ready: press Enter 4 times.");
        Properties p = new Properties();
        do {
            p.setProperty("title", title);
            p.setProperty("appName", ask("1/4 NAME OF THE GAME", "Shown under the icon on the console.", p.getProperty("appName", last.getProperty("appName", title)).trim(),
                    s -> s.isEmpty() ? "the game needs a name." : s.length() > 100 ? "100 characters at most." : null));
            p.setProperty("versionName", ask("2/4 VERSION", "The number players see, for example 1.0, then 1.1 for the next one.",
                    p.getProperty("versionName", update ? next(last.getProperty("versionName", "1.0")) : last.getProperty("versionName", "1.0")).trim(),
                    s -> s.isEmpty() || s.length() > 50 ? "1 to 50 characters." : null));
            p.setProperty("versionCode", ask("3/4 BUILD NUMBER", "A counter for the console: 1 for the first APK, then 1 more each time.\nThe console refuses an update with a smaller number.",
                    p.getProperty("versionCode", update ? "" + (lastBuild == Integer.MAX_VALUE ? lastBuild : lastBuild + 1) : last.getProperty("versionCode", "1")).trim(), s -> {
                        try { if (Integer.parseInt(s) >= least) return null; } catch (NumberFormatException e) { /* said below */ }
                        return "type a whole number, " + least + " or more.";
                    }));
            while (true) {
                p.setProperty("packageId", ask("4/4 PACKAGE NAME", "The unique id of your game for Android. Players do not see it.\nNever change it once the game is released: players would lose their saves.",
                        p.getProperty("packageId", oldId), s -> {
                            Path other = home.resolve("settings").resolve(s + ".properties");
                            if (idError(s) != null) return idError(s);
                            return s.equals(known) || !Files.exists(other) ? null
                                    : "it is already used by your game \"" + load(other).getProperty("appName") + "\": one would replace the other on the console.";
                        }));
                if (!update || KEYBOARD == null || p.getProperty("packageId").equals(oldId)) break;
                if (yes("  This is not the package name of the last APK (" + oldId + ").\n  The console will see another game, without the players' saves. Are you sure?")) break;
                p.setProperty("packageId", oldId);
            }
            System.out.println("\n------------------------------------------------------------\n  Name    : " + p.getProperty("appName") + "\n  Version : " + p.getProperty("versionName")
                    + ", build " + p.getProperty("versionCode") + "\n  Package : " + p.getProperty("packageId") + "\n  Folder  : " + www
                    + "\n------------------------------------------------------------");
        } while (KEYBOARD != null && !yes("Is everything right?"));
        return p;
    }

    static Path make(Path export, Path home) throws Exception {
        Path www = Files.exists(export.resolve("index.html")) ? export : export.resolve("www");
        if (!Files.exists(www.resolve("index.html")))
            throw new Problem("No index.html in " + export + "\nIn RPG Maker MV: File > Deployment > Web browsers, then give the folder it creates.");
        Properties p = settings(export, www, home);
        String name = p.getProperty("appName"), id = p.getProperty("packageId"), version = p.getProperty("versionName");
        int code = Integer.parseInt(p.getProperty("versionCode"));

        System.out.println("\n[1/3] PICTURES");
        Path tile = picture(export, www, "banner.png", "ouya_icon.png"), icon = picture(export, www, "icon.png", "ic_launcher.png");
        if (tile == null) System.out.println("  Banner  : none, a plain \"MV\" picture is used\n            To have yours in the OUYA menu: banner.png, 732x412, in " + export);
        else {
            int[] s = size(tile);
            System.out.println("  Banner  : " + tile + " (" + s[0] + "x" + s[1] + ")");
            if (s[0] != 732 || s[1] != 412) System.out.println("  WARNING : the OUYA menu expects 732x412, this banner may look stretched or blurred");
        }
        boolean fromGame = icon == null && Files.exists(www.resolve("icon/icon.png"));
        if (fromGame) icon = www.resolve("icon/icon.png");
        if (icon == null) System.out.println("  Icon    : none, a plain \"MV\" icon is used\n            To have yours: icon.png, square, 192x192, in " + export);
        else {
            int[] s = size(icon);
            System.out.println("  Icon    : " + icon + " (" + s[0] + "x" + s[1] + ")" + (fromGame ? "\n            This is the project's own icon. To use another: icon.png, 192x192, in " + export : ""));
            if (s[0] != s[1]) System.out.println("  WARNING : the icon should be square (192x192)");
            if (s[0] > 512 || s[1] > 512) System.out.println("  WARNING : the icon is large, 192x192 is enough");
        }

        sounds(www);
        System.out.println("\n[3/3] APK");

        UnaryOperator<String> names = s -> s.replace("com.mvouya.template", id).replace("MVOUYA_APP_NAME", name).replace("MVOUYA_VERSION", version);
        Path out = home.resolve("out"), unsigned = Files.createTempFile("mvouya", ".apk");
        Files.createDirectories(out);
        Path apk = out.resolve(name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_") + ".apk");
        try {
            try (ZipFile in = new ZipFile(home.resolve("lib/template.apk").toFile());
                 Apk zip = new Apk(new Counter(new BufferedOutputStream(Files.newOutputStream(unsigned))))) {
                for (ZipEntry e : Collections.list(in.entries())) {
                    String n = e.getName();
                    if (n.startsWith("META-INF/")) continue;
                    byte[] b = in.getInputStream(e).readAllBytes();
                    if (n.equals("AndroidManifest.xml")) b = manifest(b, names, code);
                    else if (n.equals("resources.arsc")) b = resources(b, names, id);
                    else if (tile != null && n.endsWith("/ouya_icon.png")) b = Files.readAllBytes(tile);
                    else if (icon != null && n.endsWith("/ic_launcher.png")) b = Files.readAllBytes(icon);
                    add(zip, n, b, e.getMethod() == ZipEntry.STORED);
                }
                addGame(zip, www);
            }
            sign(unsigned, apk, home);
        } finally {
            Files.deleteIfExists(unsigned);
        }
        Path saved = home.resolve("settings").resolve(id + ".properties");      // proposed the next time
        Files.createDirectories(saved.getParent());
        try (Writer w = Files.newBufferedWriter(saved)) { p.store(w, "Written by make-apk: your last answers for this game"); }
        System.out.println("  Answers : saved for the next time in " + saved.getParent());
        return apk;
    }

    static Path picture(Path export, Path www, String... names) {
        return Stream.of(export, www).flatMap(d -> Stream.of(names).map(d::resolve)).filter(Files::exists).findFirst().orElse(null);
    }

    /** Width and height of a PNG, from its header. */
    static int[] size(Path png) throws Exception {
        try (DataInputStream in = new DataInputStream(Files.newInputStream(png))) {
            if (in.readLong() != 0x89504e470d0a1a0aL) throw new EOFException();
            in.readLong();
            return new int[] {in.readInt(), in.readInt()};
        } catch (EOFException e) {
            throw new Problem(png + " is not a PNG picture. Open it in a picture editor and save it as PNG (renaming the file is not enough).");
        }
    }

    static void sounds(Path www) throws IOException {
        System.out.println("\n[2/3] MUSIC AND SOUNDS (www/audio, .m4a files)");
        String[][] kinds = {{"bgm", "Music   "}, {"bgs", "Ambience"}, {"me", "Jingles "}, {"se", "Effects "}};
        List<String> oggOnly = new ArrayList<>();
        int copies = 0;
        for (String[] k : kinds) {
            Set<String> good = new TreeSet<>(), ogg = new TreeSet<>();
            Path dir = www.resolve("audio").resolve(k[0]);
            if (Files.isDirectory(dir)) try (Stream<Path> s = Files.walk(dir)) {
                for (Path f : (Iterable<Path>) s.filter(Files::isRegularFile)::iterator) {
                    String n = dir.relativize(f).toString().replace('\\', '/');
                    int dot = n.lastIndexOf('.');
                    if (dot < 0) continue;
                    String ext = n.substring(dot + 1).toLowerCase(Locale.ROOT);
                    if (ext.equals("m4a") || ext.equals("rpgmvm")) good.add(n.substring(0, dot));
                    else if (ext.equals("ogg") || ext.equals("rpgmvo")) ogg.add(n.substring(0, dot));
                }
            }
            copies += ogg.size();
            ogg.removeAll(good);
            copies -= ogg.size();
            for (String n : ogg) oggOnly.add(k[0] + "/" + n);
            System.out.println("  " + k[1] + ": " + good.size() + " ready" + (ogg.isEmpty() ? "" : ", " + ogg.size() + " only as .ogg"));
        }
        if (copies > 0) System.out.println("  Note    : " + copies + " .ogg copies are not used, delete them from www/audio for a smaller APK");
        if (!oggOnly.isEmpty()) {
            System.out.println("  WARNING : sounds without a .m4a file. They play, but music may loop or resume at the wrong place:");
            for (String n : oggOnly.subList(0, Math.min(10, oggOnly.size()))) System.out.println("            " + n);
            if (oggOnly.size() > 10) System.out.println("            and " + (oggOnly.size() - 10) + " more");
            System.out.println("            Add the .m4a next to each .ogg, same name.");
        }
    }

    static String title(Path www) throws Exception {
        Path f = www.resolve("data/System.json");
        if (!Files.exists(f)) throw new Problem("No data/System.json in " + www + ": is it an RPG Maker MV web export?");
        return title(new String(Files.readAllBytes(f), StandardCharsets.UTF_8));
    }

    static String title(String json) {
        Matcher m = Pattern.compile("\"gameTitle\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").matcher(json);
        if (!m.find()) return "";
        Matcher u = Pattern.compile("\\\\(u([0-9a-fA-F]{4})|.)").matcher(m.group(1));
        StringBuffer s = new StringBuffer();
        while (u.find()) u.appendReplacement(s, Matcher.quoteReplacement(u.group(2) == null ? ("nrtbf".contains(u.group(1)) ? " " : u.group(1)) : "" + (char) Integer.parseInt(u.group(2), 16)));
        return u.appendTail(s).toString().trim();
    }

    static void addGame(Apk zip, Path www) throws Exception {
        List<Path> files = new ArrayList<>();
        try (Stream<Path> s = Files.walk(www)) { s.filter(Files::isRegularFile).sorted().forEach(files::add); }
        for (Path f : files) {
            String rel = www.relativize(f).toString().replace('\\', '/');
            if (rel.startsWith("save/") || rel.equals("game.properties") || rel.equals("ouya_icon.png") || rel.equals("ic_launcher.png") || rel.equals("banner.png") || rel.equals("icon.png")) continue;
            byte[] b = Files.readAllBytes(f);
            if (rel.equals("index.html")) b = index(new String(b, StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8);
            add(zip, "assets/www/" + rel, b, STORED.contains(rel.substring(rel.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT)));
        }
        System.out.println("  Files   : " + files.size());
    }

    /** One more line in the packaged index.html: loads assets/ouya/boot.js just before the game starts. */
    static String index(String html) throws Problem {
        Matcher m = Pattern.compile("(?i)<script[^>]*src=\"js/main\\.js\"").matcher(html);
        if (!m.find()) throw new Problem("index.html does not load js/main.js: is it an RPG Maker MV web export?");
        return html.substring(0, m.start()) + "<script type=\"text/javascript\" src=\"../ouya/boot.js\"></script>\n        " + html.substring(m.start());
    }

    static class Counter extends FilterOutputStream {
        long count;
        Counter(OutputStream o) { super(o); }
        @Override public void write(int b) throws IOException { out.write(b); count++; }
        @Override public void write(byte[] b, int off, int n) throws IOException { out.write(b, off, n); count += n; }
    }

    static class Apk extends ZipOutputStream {
        final Counter at;
        Apk(Counter c) { super(c); at = c; }
    }

    static void add(Apk zip, String name, byte[] b, boolean stored) throws IOException {
        ZipEntry e = new ZipEntry(name);
        e.setTime(315619200000L);   // same input, same file
        if (stored) {               // Android plays sounds straight from the APK: they must not be compressed
            CRC32 crc = new CRC32();
            crc.update(b);
            e.setMethod(ZipEntry.STORED);
            e.setSize(b.length);
            e.setCrc(crc.getValue());
            int pad = (int) (-(zip.at.count + 30 + name.getBytes(StandardCharsets.UTF_8).length + 6) & 3);
            byte[] extra = new byte[6 + pad];   // "aligned to 4 bytes", Android's own format: kept by ApkSigner
            little(extra).putShort((short) 0xd935).putShort((short) (2 + pad)).putShort((short) 4);
            e.setExtra(extra);
        }
        zip.putNextEntry(e);
        zip.write(b);
        zip.closeEntry();
    }

    //---------------------------------------------------------------- Android binary files

    static byte[] manifest(byte[] b, UnaryOperator<String> names, int code) throws Problem {
        ByteBuffer r = little(replaceStrings(b, 8, names));
        int found = 0;
        for (int i = 0; i + 4 <= r.capacity(); i += 4) if (r.getInt(i) == 1954115685) { r.putInt(i, code); found++; }
        if (found != 1) throw new Problem("damaged template.apk (version)");
        return r.array();
    }

    static byte[] resources(byte[] b, UnaryOperator<String> names, String id) throws Problem {
        ByteBuffer r = little(replaceStrings(b, 12, names));
        int at = 12 + r.getInt(16);   // the package follows the strings
        if (r.getShort(at) != 0x0200) throw new Problem("damaged template.apk (resources)");
        for (int i = 0; i < 128; i++) r.putChar(at + 12 + 2 * i, i < id.length() ? id.charAt(i) : 0);
        return r.array();
    }

    static ByteBuffer little(byte[] b) { return ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN); }

    /** Rewrites the string pool at `at` of a compiled Android XML or resource table. */
    static byte[] replaceStrings(byte[] file, int at, UnaryOperator<String> change) {
        ByteBuffer f = little(file);
        int header = f.getShort(at + 2), size = f.getInt(at + 4), count = f.getInt(at + 8), styles = f.getInt(at + 12);
        boolean utf8 = (f.getInt(at + 16) & 0x100) != 0;
        int strings = at + f.getInt(at + 20), styleStart = f.getInt(at + 24);
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        int[] offsets = new int[count];
        for (int i = 0; i < count; i++) {
            offsets[i] = data.size();
            int p = strings + f.getInt(at + header + 4 * i);
            if (utf8) {
                p += (file[p] & 0x80) != 0 ? 2 : 1;
                int n = file[p++] & 0xff;
                if ((n & 0x80) != 0) n = (n & 0x7f) << 8 | file[p++] & 0xff;
                String s = change.apply(new String(file, p, n, StandardCharsets.UTF_8));
                byte[] out = s.getBytes(StandardCharsets.UTF_8);
                length8(data, s.length());
                length8(data, out.length);
                data.write(out, 0, out.length);
                data.write(0);
            } else {
                int n = f.getShort(p) & 0xffff;
                p += 2;
                if ((n & 0x8000) != 0) { n = (n & 0x7fff) << 16 | f.getShort(p) & 0xffff; p += 2; }
                byte[] out = change.apply(new String(file, p, 2 * n, StandardCharsets.UTF_16LE)).getBytes(StandardCharsets.UTF_16LE);
                int m = out.length / 2;
                if (m > 0x7fff) { data.write(m >> 16); data.write(m >> 24 | 0x80); }
                data.write(m); data.write(m >> 8);
                data.write(out, 0, out.length);
                data.write(0); data.write(0);
            }
        }
        while (data.size() % 4 != 0) data.write(0);
        int tables = header + 4 * (count + styles), styleBytes = styles > 0 ? size - styleStart : 0;
        int newSize = tables + data.size() + styleBytes, grow = newSize - size;
        ByteBuffer r = ByteBuffer.allocate(file.length + grow).order(ByteOrder.LITTLE_ENDIAN);
        r.put(file, 0, at + tables).put(data.toByteArray());
        if (styles > 0) r.put(file, at + styleStart, styleBytes);
        r.put(file, at + size, file.length - at - size);
        for (int i = 0; i < count; i++) r.putInt(at + header + 4 * i, offsets[i]);
        r.putInt(4, r.capacity()).putInt(at + 4, newSize).putInt(at + 16, f.getInt(at + 16) & ~1);   // no longer sorted
        r.putInt(at + 20, tables).putInt(at + 24, styles > 0 ? tables + data.size() : 0);
        return r.array();
    }

    static void length8(ByteArrayOutputStream o, int n) {
        if (n > 0x7f) o.write(n >> 8 | 0x80);
        o.write(n);
    }

    //---------------------------------------------------------------- signature

    static void sign(Path in, Path out, Path home) throws Exception {
        Path conf = home.resolve("signing/keystore.properties");
        if (!Files.exists(conf)) newKey(conf);
        else System.out.println("  Key     : your signing key, " + conf.getParent());
        Properties k = new Properties();
        try (Reader r = Files.newBufferedReader(conf)) { k.load(r); }
        for (String n : new String[] {"storeFile", "storePassword", "keyAlias", "keyPassword"})
            if (k.getProperty(n) == null) throw new Problem(conf + " has no " + n);
        KeyStore ks;
        PrivateKey key;
        try {
            ks = KeyStore.getInstance(conf.resolveSibling(k.getProperty("storeFile")).toFile(), k.getProperty("storePassword").toCharArray());
            key = (PrivateKey) ks.getKey(k.getProperty("keyAlias"), k.getProperty("keyPassword").toCharArray());
        } catch (IOException | GeneralSecurityException e) {
            throw new Problem("Cannot read the signing key described in " + conf + ": " + e.getMessage());
        }
        if (key == null) throw new Problem("No key named " + k.getProperty("keyAlias") + " in " + k.getProperty("storeFile"));
        X509Certificate cert = (X509Certificate) ks.getCertificate(k.getProperty("keyAlias"));
        new ApkSigner.Builder(Collections.singletonList(new ApkSigner.SignerConfig.Builder("CERT", key, Collections.singletonList(cert)).build()))
                .setInputApk(in.toFile()).setOutputApk(out.toFile()).setMinSdkVersion(16)
                .setV1SigningEnabled(true).setV2SigningEnabled(true).setV3SigningEnabled(false).build().sign();
    }

    static void newKey(Path conf) throws Exception {
        Files.createDirectories(conf.getParent());
        Path store = conf.resolveSibling("my-key.p12");
        if (Files.exists(store)) throw new Problem(store + " exists but " + conf + " is missing: put it back, or your players cannot update");
        byte[] r = new byte[18];
        new SecureRandom().nextBytes(r);
        String pass = Base64.getUrlEncoder().encodeToString(r).replace('-', 'x');   // a leading - would look like an option
        Process p = new ProcessBuilder(Paths.get(System.getProperty("java.home"), "bin", "keytool").toString(), "-genkeypair", "-keystore", store.toString(),
                "-storetype", "PKCS12", "-storepass", pass, "-alias", "mygames", "-keyalg", "RSA", "-keysize", "2048", "-sigalg", "SHA256withRSA",
                "-validity", "20000", "-dname", "CN=RPG Maker MV game").redirectErrorStream(true).start();
        String log = new String(p.getInputStream().readAllBytes(), Charset.defaultCharset());
        if (p.waitFor() != 0) throw new Problem("Cannot create the signing key: " + log);
        Files.write(conf, Arrays.asList("storeFile=my-key.p12", "storePassword=" + pass, "keyAlias=mygames", "keyPassword=" + pass));
        System.out.println("  Key     : your own signing key was created in " + conf.getParent() + "\n            KEEP A COPY of that folder: without it, an update cannot replace the installed game (saves would be lost).");
    }
}
