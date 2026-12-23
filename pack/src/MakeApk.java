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
            if (a[0].isEmpty() && !Files.exists(home.resolve("www/index.html")))
                throw new Problem("No game found: put the www folder of your RPG Maker MV web export in\n" + home + "\nand run make-apk again.");
            System.out.println("\nDone: " + make(a[0].isEmpty() ? home : Paths.get(a[0]), home));
        } catch (Problem e) {
            System.err.println("\n[ERROR] " + e.getMessage());
            System.exit(1);
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(2);
        }
    }

    static Path make(Path export, Path home) throws Exception {
        Path www = Files.exists(export.resolve("index.html")) ? export : export.resolve("www");
        if (!Files.exists(www.resolve("index.html")))
            throw new Problem("No index.html in " + export + "\nIn RPG Maker MV: File > Deployment > Web browsers, then give the folder it creates.");
        Properties p = new Properties();
        Path own = Stream.of(export, www).map(d -> d.resolve("game.properties")).filter(Files::exists).findFirst().orElse(null);
        if (own != null) try (Reader r = Files.newBufferedReader(own)) { p.load(r); }

        String title = title(www);
        String name = p.getProperty("appName", title).trim();
        String id = p.getProperty("packageId", "com.mvouya.g" + Normalizer.normalize(title, Normalizer.Form.NFD).replaceAll("[^A-Za-z0-9]", "").toLowerCase(Locale.ROOT)).trim();
        if (name.isEmpty()) throw new Problem("The game has no title: set one in RPG Maker, or appName in " + export.resolve("game.properties"));
        if (!id.matches("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+") || id.length() > 100 || id.equals("com.mvouya.g"))
            throw new Problem("\"" + id + "\" is not a valid package id: put a line like  packageId=com.mystudio.mygame  in " + export.resolve("game.properties"));
        int code;
        try { code = Integer.parseInt(p.getProperty("versionCode", "1").trim()); } catch (NumberFormatException e) { throw new Problem("versionCode must be a whole number (2147483647 at most)"); }
        if (code < 1) throw new Problem("versionCode must be 1 or more");
        String version = p.getProperty("versionName", "1.0").trim();
        System.out.println("Name    : " + name + "\nPackage : " + id + "\nVersion : " + version + " (" + code + ")");

        Path tile = icon(export, www, "ouya_icon.png"), icon = icon(export, www, "ic_launcher.png");
        if (icon == null && Files.exists(www.resolve("icon/icon.png"))) icon = www.resolve("icon/icon.png");
        if (tile == null) System.out.println("Note    : no ouya_icon.png (732x412) in the export folder, the default tile is used");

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
        return apk;
    }

    static Path icon(Path export, Path www, String name) {
        return Stream.of(export, www).map(d -> d.resolve(name)).filter(Files::exists).findFirst().orElse(null);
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
            if (rel.startsWith("save/") || rel.equals("game.properties") || rel.equals("ouya_icon.png") || rel.equals("ic_launcher.png")) continue;
            byte[] b = Files.readAllBytes(f);
            if (rel.equals("index.html")) b = index(new String(b, StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8);
            add(zip, "assets/www/" + rel, b, STORED.contains(rel.substring(rel.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT)));
        }
        System.out.println("Files   : " + files.size());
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
        System.out.println("Key     : created in " + conf.getParent() + "\n          KEEP A COPY of that folder: without it, an update cannot replace the installed game (saves would be lost).");
    }
}
