import re,sys
src=open(sys.argv[1]).read()
names=re.findall(r'GL_APICALL\s+[\w\s\*]+?GL_APIENTRY\s+(gl\w+)\s*\(',src)
hook={'glGetString','glRenderbufferStorage','glFramebufferRenderbuffer','glDeleteRenderbuffers'}
names=[n for n in dict.fromkeys(names) if n not in hook]
with open('stubs.S','w',newline='\n') as f:
    f.write('.syntax unified\n.arm\n.text\n')
    for i,n in enumerate(names):   # tail-jump through the table, all argument registers untouched
        f.write(f'.globl {n}\n.type {n},%function\n{n}:\n ldr ip,1f\n0: add ip,pc,ip\n ldr pc,[ip,#{i*4}]\n1: .word gl_table-(0b+8)\n.size {n},.-{n}\n')
with open('names.h','w',newline='\n') as f:
    f.write('static const char*const names[]={'+','.join(f'"{n}"' for n in names)+'};\n#define N %d\n'%len(names))
print(len(names))
