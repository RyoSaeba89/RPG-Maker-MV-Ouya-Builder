/* Sits between Crosswalk and the Tegra 3 driver: provides GL_OES_packed_depth_stencil,
 * which Chromium requires for WebGL and the driver lacks. A packed renderbuffer is
 * a STENCIL_INDEX8 one plus a companion DEPTH_COMPONENT16 one. */
#include <dlfcn.h>
#include <string.h>
#include <stdlib.h>
#include <pthread.h>
#include <android/log.h>
#include <sys/system_properties.h>
#include <GLES2/gl2.h>
#include <GLES2/gl2ext.h>
#include "names.h"
#define LOG(...) __android_log_print(ANDROID_LOG_INFO,"glshim",__VA_ARGS__)
__attribute__((visibility("hidden"))) void *gl_table[N];
static const GLubyte *(*r_getString)(GLenum);
static void (*r_storage)(GLenum,GLenum,GLsizei,GLsizei);
static void (*r_attach)(GLenum,GLenum,GLenum,GLuint);
static void (*r_delete)(GLsizei,const GLuint*);
/* renderbuffer names -> companion depth buffer. Chromium's GL thread(s) share one context group. */
#define MAX 256
static struct { GLuint rb, depth; } map[MAX];
static pthread_mutex_t mu=PTHREAD_MUTEX_INITIALIZER;
static int find(GLuint rb){ for(int i=0;i<MAX;i++) if(map[i].rb==rb) return i; return -1; }
__attribute__((constructor)) static void init(void){
  void *h=dlopen("/system/lib/libGLESv2.so",RTLD_NOW);
  if(!h){LOG("no libGLESv2: %s",dlerror());abort();}
  for(int i=0;i<N;i++) if(!(gl_table[i]=dlsym(h,names[i]))) LOG("missing %s",names[i]);
  r_getString=dlsym(h,"glGetString"); r_storage=dlsym(h,"glRenderbufferStorage");
  r_attach=dlsym(h,"glFramebufferRenderbuffer"); r_delete=dlsym(h,"glDeleteRenderbuffers");
}
const GLubyte *glGetString(GLenum e){
  const GLubyte *s=r_getString(e);
  char v[PROP_VALUE_MAX]="";__system_property_get("debug.glshim",v);if(v[0]=='0')return s;
  if(e!=GL_EXTENSIONS||!s||strstr((const char*)s,"GL_OES_packed_depth_stencil")) return s;
  static char *ext;
  pthread_mutex_lock(&mu);
  if(!ext){ ext=malloc(strlen((const char*)s)+40); strcpy(ext,(const char*)s); strcat(ext," GL_OES_packed_depth_stencil"); LOG("ext: %s",ext); }
  pthread_mutex_unlock(&mu);
  return (const GLubyte*)ext;
}
void glRenderbufferStorage(GLenum t,GLenum f,GLsizei w,GLsizei h){
  GLint rb=0; glGetIntegerv(GL_RENDERBUFFER_BINDING,&rb);
  pthread_mutex_lock(&mu);
  int i=find(rb);
  if(f!=GL_DEPTH24_STENCIL8_OES){
    if(i>=0){ r_delete(1,&map[i].depth); map[i].rb=0; }
    r_storage(t,f,w,h);
  } else {
    if(i<0&&(i=find(0))>=0){ map[i].rb=rb; glGenRenderbuffers(1,&map[i].depth); }
    if(i<0) LOG("packed table full");
    else { glBindRenderbuffer(t,map[i].depth); r_storage(t,GL_DEPTH_COMPONENT16,w,h); glBindRenderbuffer(t,rb); }
    r_storage(t,GL_STENCIL_INDEX8,w,h);
    LOG("packed %dx%d rb %d",w,h,rb);
  }
  pthread_mutex_unlock(&mu);
}
void glFramebufferRenderbuffer(GLenum t,GLenum a,GLenum rt,GLuint rb){
  if(rb&&a==GL_DEPTH_ATTACHMENT){
    pthread_mutex_lock(&mu); int i=find(rb); if(i>=0) rb=map[i].depth; pthread_mutex_unlock(&mu);
  }
  r_attach(t,a,rt,rb);
}
void glDeleteRenderbuffers(GLsizei n,const GLuint *r){
  pthread_mutex_lock(&mu);
  for(int k=0;k<n;k++){ int i=r[k]?find(r[k]):-1; if(i>=0){ r_delete(1,&map[i].depth); map[i].rb=0; } }
  pthread_mutex_unlock(&mu);
  r_delete(n,r);
}
