.syntax unified
.arm
.text
.globl glActiveTexture
.type glActiveTexture,%function
glActiveTexture:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#0]
1: .word gl_table-(0b+8)
.size glActiveTexture,.-glActiveTexture
.globl glAttachShader
.type glAttachShader,%function
glAttachShader:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#4]
1: .word gl_table-(0b+8)
.size glAttachShader,.-glAttachShader
.globl glBindAttribLocation
.type glBindAttribLocation,%function
glBindAttribLocation:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#8]
1: .word gl_table-(0b+8)
.size glBindAttribLocation,.-glBindAttribLocation
.globl glBindBuffer
.type glBindBuffer,%function
glBindBuffer:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#12]
1: .word gl_table-(0b+8)
.size glBindBuffer,.-glBindBuffer
.globl glBindFramebuffer
.type glBindFramebuffer,%function
glBindFramebuffer:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#16]
1: .word gl_table-(0b+8)
.size glBindFramebuffer,.-glBindFramebuffer
.globl glBindRenderbuffer
.type glBindRenderbuffer,%function
glBindRenderbuffer:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#20]
1: .word gl_table-(0b+8)
.size glBindRenderbuffer,.-glBindRenderbuffer
.globl glBindTexture
.type glBindTexture,%function
glBindTexture:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#24]
1: .word gl_table-(0b+8)
.size glBindTexture,.-glBindTexture
.globl glBlendColor
.type glBlendColor,%function
glBlendColor:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#28]
1: .word gl_table-(0b+8)
.size glBlendColor,.-glBlendColor
.globl glBlendEquation
.type glBlendEquation,%function
glBlendEquation:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#32]
1: .word gl_table-(0b+8)
.size glBlendEquation,.-glBlendEquation
.globl glBlendEquationSeparate
.type glBlendEquationSeparate,%function
glBlendEquationSeparate:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#36]
1: .word gl_table-(0b+8)
.size glBlendEquationSeparate,.-glBlendEquationSeparate
.globl glBlendFunc
.type glBlendFunc,%function
glBlendFunc:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#40]
1: .word gl_table-(0b+8)
.size glBlendFunc,.-glBlendFunc
.globl glBlendFuncSeparate
.type glBlendFuncSeparate,%function
glBlendFuncSeparate:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#44]
1: .word gl_table-(0b+8)
.size glBlendFuncSeparate,.-glBlendFuncSeparate
.globl glBufferData
.type glBufferData,%function
glBufferData:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#48]
1: .word gl_table-(0b+8)
.size glBufferData,.-glBufferData
.globl glBufferSubData
.type glBufferSubData,%function
glBufferSubData:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#52]
1: .word gl_table-(0b+8)
.size glBufferSubData,.-glBufferSubData
.globl glCheckFramebufferStatus
.type glCheckFramebufferStatus,%function
glCheckFramebufferStatus:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#56]
1: .word gl_table-(0b+8)
.size glCheckFramebufferStatus,.-glCheckFramebufferStatus
.globl glClear
.type glClear,%function
glClear:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#60]
1: .word gl_table-(0b+8)
.size glClear,.-glClear
.globl glClearColor
.type glClearColor,%function
glClearColor:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#64]
1: .word gl_table-(0b+8)
.size glClearColor,.-glClearColor
.globl glClearDepthf
.type glClearDepthf,%function
glClearDepthf:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#68]
1: .word gl_table-(0b+8)
.size glClearDepthf,.-glClearDepthf
.globl glClearStencil
.type glClearStencil,%function
glClearStencil:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#72]
1: .word gl_table-(0b+8)
.size glClearStencil,.-glClearStencil
.globl glColorMask
.type glColorMask,%function
glColorMask:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#76]
1: .word gl_table-(0b+8)
.size glColorMask,.-glColorMask
.globl glCompileShader
.type glCompileShader,%function
glCompileShader:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#80]
1: .word gl_table-(0b+8)
.size glCompileShader,.-glCompileShader
.globl glCompressedTexImage2D
.type glCompressedTexImage2D,%function
glCompressedTexImage2D:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#84]
1: .word gl_table-(0b+8)
.size glCompressedTexImage2D,.-glCompressedTexImage2D
.globl glCompressedTexSubImage2D
.type glCompressedTexSubImage2D,%function
glCompressedTexSubImage2D:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#88]
1: .word gl_table-(0b+8)
.size glCompressedTexSubImage2D,.-glCompressedTexSubImage2D
.globl glCopyTexImage2D
.type glCopyTexImage2D,%function
glCopyTexImage2D:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#92]
1: .word gl_table-(0b+8)
.size glCopyTexImage2D,.-glCopyTexImage2D
.globl glCopyTexSubImage2D
.type glCopyTexSubImage2D,%function
glCopyTexSubImage2D:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#96]
1: .word gl_table-(0b+8)
.size glCopyTexSubImage2D,.-glCopyTexSubImage2D
.globl glCreateProgram
.type glCreateProgram,%function
glCreateProgram:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#100]
1: .word gl_table-(0b+8)
.size glCreateProgram,.-glCreateProgram
.globl glCreateShader
.type glCreateShader,%function
glCreateShader:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#104]
1: .word gl_table-(0b+8)
.size glCreateShader,.-glCreateShader
.globl glCullFace
.type glCullFace,%function
glCullFace:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#108]
1: .word gl_table-(0b+8)
.size glCullFace,.-glCullFace
.globl glDeleteBuffers
.type glDeleteBuffers,%function
glDeleteBuffers:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#112]
1: .word gl_table-(0b+8)
.size glDeleteBuffers,.-glDeleteBuffers
.globl glDeleteFramebuffers
.type glDeleteFramebuffers,%function
glDeleteFramebuffers:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#116]
1: .word gl_table-(0b+8)
.size glDeleteFramebuffers,.-glDeleteFramebuffers
.globl glDeleteProgram
.type glDeleteProgram,%function
glDeleteProgram:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#120]
1: .word gl_table-(0b+8)
.size glDeleteProgram,.-glDeleteProgram
.globl glDeleteShader
.type glDeleteShader,%function
glDeleteShader:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#124]
1: .word gl_table-(0b+8)
.size glDeleteShader,.-glDeleteShader
.globl glDeleteTextures
.type glDeleteTextures,%function
glDeleteTextures:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#128]
1: .word gl_table-(0b+8)
.size glDeleteTextures,.-glDeleteTextures
.globl glDepthFunc
.type glDepthFunc,%function
glDepthFunc:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#132]
1: .word gl_table-(0b+8)
.size glDepthFunc,.-glDepthFunc
.globl glDepthMask
.type glDepthMask,%function
glDepthMask:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#136]
1: .word gl_table-(0b+8)
.size glDepthMask,.-glDepthMask
.globl glDepthRangef
.type glDepthRangef,%function
glDepthRangef:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#140]
1: .word gl_table-(0b+8)
.size glDepthRangef,.-glDepthRangef
.globl glDetachShader
.type glDetachShader,%function
glDetachShader:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#144]
1: .word gl_table-(0b+8)
.size glDetachShader,.-glDetachShader
.globl glDisable
.type glDisable,%function
glDisable:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#148]
1: .word gl_table-(0b+8)
.size glDisable,.-glDisable
.globl glDisableVertexAttribArray
.type glDisableVertexAttribArray,%function
glDisableVertexAttribArray:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#152]
1: .word gl_table-(0b+8)
.size glDisableVertexAttribArray,.-glDisableVertexAttribArray
.globl glDrawArrays
.type glDrawArrays,%function
glDrawArrays:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#156]
1: .word gl_table-(0b+8)
.size glDrawArrays,.-glDrawArrays
.globl glDrawElements
.type glDrawElements,%function
glDrawElements:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#160]
1: .word gl_table-(0b+8)
.size glDrawElements,.-glDrawElements
.globl glEnable
.type glEnable,%function
glEnable:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#164]
1: .word gl_table-(0b+8)
.size glEnable,.-glEnable
.globl glEnableVertexAttribArray
.type glEnableVertexAttribArray,%function
glEnableVertexAttribArray:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#168]
1: .word gl_table-(0b+8)
.size glEnableVertexAttribArray,.-glEnableVertexAttribArray
.globl glFinish
.type glFinish,%function
glFinish:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#172]
1: .word gl_table-(0b+8)
.size glFinish,.-glFinish
.globl glFlush
.type glFlush,%function
glFlush:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#176]
1: .word gl_table-(0b+8)
.size glFlush,.-glFlush
.globl glFramebufferTexture2D
.type glFramebufferTexture2D,%function
glFramebufferTexture2D:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#180]
1: .word gl_table-(0b+8)
.size glFramebufferTexture2D,.-glFramebufferTexture2D
.globl glFrontFace
.type glFrontFace,%function
glFrontFace:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#184]
1: .word gl_table-(0b+8)
.size glFrontFace,.-glFrontFace
.globl glGenBuffers
.type glGenBuffers,%function
glGenBuffers:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#188]
1: .word gl_table-(0b+8)
.size glGenBuffers,.-glGenBuffers
.globl glGenerateMipmap
.type glGenerateMipmap,%function
glGenerateMipmap:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#192]
1: .word gl_table-(0b+8)
.size glGenerateMipmap,.-glGenerateMipmap
.globl glGenFramebuffers
.type glGenFramebuffers,%function
glGenFramebuffers:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#196]
1: .word gl_table-(0b+8)
.size glGenFramebuffers,.-glGenFramebuffers
.globl glGenRenderbuffers
.type glGenRenderbuffers,%function
glGenRenderbuffers:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#200]
1: .word gl_table-(0b+8)
.size glGenRenderbuffers,.-glGenRenderbuffers
.globl glGenTextures
.type glGenTextures,%function
glGenTextures:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#204]
1: .word gl_table-(0b+8)
.size glGenTextures,.-glGenTextures
.globl glGetActiveAttrib
.type glGetActiveAttrib,%function
glGetActiveAttrib:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#208]
1: .word gl_table-(0b+8)
.size glGetActiveAttrib,.-glGetActiveAttrib
.globl glGetActiveUniform
.type glGetActiveUniform,%function
glGetActiveUniform:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#212]
1: .word gl_table-(0b+8)
.size glGetActiveUniform,.-glGetActiveUniform
.globl glGetAttachedShaders
.type glGetAttachedShaders,%function
glGetAttachedShaders:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#216]
1: .word gl_table-(0b+8)
.size glGetAttachedShaders,.-glGetAttachedShaders
.globl glGetAttribLocation
.type glGetAttribLocation,%function
glGetAttribLocation:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#220]
1: .word gl_table-(0b+8)
.size glGetAttribLocation,.-glGetAttribLocation
.globl glGetBooleanv
.type glGetBooleanv,%function
glGetBooleanv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#224]
1: .word gl_table-(0b+8)
.size glGetBooleanv,.-glGetBooleanv
.globl glGetBufferParameteriv
.type glGetBufferParameteriv,%function
glGetBufferParameteriv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#228]
1: .word gl_table-(0b+8)
.size glGetBufferParameteriv,.-glGetBufferParameteriv
.globl glGetError
.type glGetError,%function
glGetError:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#232]
1: .word gl_table-(0b+8)
.size glGetError,.-glGetError
.globl glGetFloatv
.type glGetFloatv,%function
glGetFloatv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#236]
1: .word gl_table-(0b+8)
.size glGetFloatv,.-glGetFloatv
.globl glGetFramebufferAttachmentParameteriv
.type glGetFramebufferAttachmentParameteriv,%function
glGetFramebufferAttachmentParameteriv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#240]
1: .word gl_table-(0b+8)
.size glGetFramebufferAttachmentParameteriv,.-glGetFramebufferAttachmentParameteriv
.globl glGetIntegerv
.type glGetIntegerv,%function
glGetIntegerv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#244]
1: .word gl_table-(0b+8)
.size glGetIntegerv,.-glGetIntegerv
.globl glGetProgramiv
.type glGetProgramiv,%function
glGetProgramiv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#248]
1: .word gl_table-(0b+8)
.size glGetProgramiv,.-glGetProgramiv
.globl glGetProgramInfoLog
.type glGetProgramInfoLog,%function
glGetProgramInfoLog:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#252]
1: .word gl_table-(0b+8)
.size glGetProgramInfoLog,.-glGetProgramInfoLog
.globl glGetRenderbufferParameteriv
.type glGetRenderbufferParameteriv,%function
glGetRenderbufferParameteriv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#256]
1: .word gl_table-(0b+8)
.size glGetRenderbufferParameteriv,.-glGetRenderbufferParameteriv
.globl glGetShaderiv
.type glGetShaderiv,%function
glGetShaderiv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#260]
1: .word gl_table-(0b+8)
.size glGetShaderiv,.-glGetShaderiv
.globl glGetShaderInfoLog
.type glGetShaderInfoLog,%function
glGetShaderInfoLog:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#264]
1: .word gl_table-(0b+8)
.size glGetShaderInfoLog,.-glGetShaderInfoLog
.globl glGetShaderPrecisionFormat
.type glGetShaderPrecisionFormat,%function
glGetShaderPrecisionFormat:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#268]
1: .word gl_table-(0b+8)
.size glGetShaderPrecisionFormat,.-glGetShaderPrecisionFormat
.globl glGetShaderSource
.type glGetShaderSource,%function
glGetShaderSource:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#272]
1: .word gl_table-(0b+8)
.size glGetShaderSource,.-glGetShaderSource
.globl glGetTexParameterfv
.type glGetTexParameterfv,%function
glGetTexParameterfv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#276]
1: .word gl_table-(0b+8)
.size glGetTexParameterfv,.-glGetTexParameterfv
.globl glGetTexParameteriv
.type glGetTexParameteriv,%function
glGetTexParameteriv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#280]
1: .word gl_table-(0b+8)
.size glGetTexParameteriv,.-glGetTexParameteriv
.globl glGetUniformfv
.type glGetUniformfv,%function
glGetUniformfv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#284]
1: .word gl_table-(0b+8)
.size glGetUniformfv,.-glGetUniformfv
.globl glGetUniformiv
.type glGetUniformiv,%function
glGetUniformiv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#288]
1: .word gl_table-(0b+8)
.size glGetUniformiv,.-glGetUniformiv
.globl glGetUniformLocation
.type glGetUniformLocation,%function
glGetUniformLocation:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#292]
1: .word gl_table-(0b+8)
.size glGetUniformLocation,.-glGetUniformLocation
.globl glGetVertexAttribfv
.type glGetVertexAttribfv,%function
glGetVertexAttribfv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#296]
1: .word gl_table-(0b+8)
.size glGetVertexAttribfv,.-glGetVertexAttribfv
.globl glGetVertexAttribiv
.type glGetVertexAttribiv,%function
glGetVertexAttribiv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#300]
1: .word gl_table-(0b+8)
.size glGetVertexAttribiv,.-glGetVertexAttribiv
.globl glGetVertexAttribPointerv
.type glGetVertexAttribPointerv,%function
glGetVertexAttribPointerv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#304]
1: .word gl_table-(0b+8)
.size glGetVertexAttribPointerv,.-glGetVertexAttribPointerv
.globl glHint
.type glHint,%function
glHint:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#308]
1: .word gl_table-(0b+8)
.size glHint,.-glHint
.globl glIsBuffer
.type glIsBuffer,%function
glIsBuffer:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#312]
1: .word gl_table-(0b+8)
.size glIsBuffer,.-glIsBuffer
.globl glIsEnabled
.type glIsEnabled,%function
glIsEnabled:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#316]
1: .word gl_table-(0b+8)
.size glIsEnabled,.-glIsEnabled
.globl glIsFramebuffer
.type glIsFramebuffer,%function
glIsFramebuffer:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#320]
1: .word gl_table-(0b+8)
.size glIsFramebuffer,.-glIsFramebuffer
.globl glIsProgram
.type glIsProgram,%function
glIsProgram:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#324]
1: .word gl_table-(0b+8)
.size glIsProgram,.-glIsProgram
.globl glIsRenderbuffer
.type glIsRenderbuffer,%function
glIsRenderbuffer:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#328]
1: .word gl_table-(0b+8)
.size glIsRenderbuffer,.-glIsRenderbuffer
.globl glIsShader
.type glIsShader,%function
glIsShader:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#332]
1: .word gl_table-(0b+8)
.size glIsShader,.-glIsShader
.globl glIsTexture
.type glIsTexture,%function
glIsTexture:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#336]
1: .word gl_table-(0b+8)
.size glIsTexture,.-glIsTexture
.globl glLineWidth
.type glLineWidth,%function
glLineWidth:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#340]
1: .word gl_table-(0b+8)
.size glLineWidth,.-glLineWidth
.globl glLinkProgram
.type glLinkProgram,%function
glLinkProgram:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#344]
1: .word gl_table-(0b+8)
.size glLinkProgram,.-glLinkProgram
.globl glPixelStorei
.type glPixelStorei,%function
glPixelStorei:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#348]
1: .word gl_table-(0b+8)
.size glPixelStorei,.-glPixelStorei
.globl glPolygonOffset
.type glPolygonOffset,%function
glPolygonOffset:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#352]
1: .word gl_table-(0b+8)
.size glPolygonOffset,.-glPolygonOffset
.globl glReadPixels
.type glReadPixels,%function
glReadPixels:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#356]
1: .word gl_table-(0b+8)
.size glReadPixels,.-glReadPixels
.globl glReleaseShaderCompiler
.type glReleaseShaderCompiler,%function
glReleaseShaderCompiler:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#360]
1: .word gl_table-(0b+8)
.size glReleaseShaderCompiler,.-glReleaseShaderCompiler
.globl glSampleCoverage
.type glSampleCoverage,%function
glSampleCoverage:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#364]
1: .word gl_table-(0b+8)
.size glSampleCoverage,.-glSampleCoverage
.globl glScissor
.type glScissor,%function
glScissor:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#368]
1: .word gl_table-(0b+8)
.size glScissor,.-glScissor
.globl glShaderBinary
.type glShaderBinary,%function
glShaderBinary:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#372]
1: .word gl_table-(0b+8)
.size glShaderBinary,.-glShaderBinary
.globl glShaderSource
.type glShaderSource,%function
glShaderSource:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#376]
1: .word gl_table-(0b+8)
.size glShaderSource,.-glShaderSource
.globl glStencilFunc
.type glStencilFunc,%function
glStencilFunc:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#380]
1: .word gl_table-(0b+8)
.size glStencilFunc,.-glStencilFunc
.globl glStencilFuncSeparate
.type glStencilFuncSeparate,%function
glStencilFuncSeparate:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#384]
1: .word gl_table-(0b+8)
.size glStencilFuncSeparate,.-glStencilFuncSeparate
.globl glStencilMask
.type glStencilMask,%function
glStencilMask:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#388]
1: .word gl_table-(0b+8)
.size glStencilMask,.-glStencilMask
.globl glStencilMaskSeparate
.type glStencilMaskSeparate,%function
glStencilMaskSeparate:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#392]
1: .word gl_table-(0b+8)
.size glStencilMaskSeparate,.-glStencilMaskSeparate
.globl glStencilOp
.type glStencilOp,%function
glStencilOp:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#396]
1: .word gl_table-(0b+8)
.size glStencilOp,.-glStencilOp
.globl glStencilOpSeparate
.type glStencilOpSeparate,%function
glStencilOpSeparate:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#400]
1: .word gl_table-(0b+8)
.size glStencilOpSeparate,.-glStencilOpSeparate
.globl glTexImage2D
.type glTexImage2D,%function
glTexImage2D:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#404]
1: .word gl_table-(0b+8)
.size glTexImage2D,.-glTexImage2D
.globl glTexParameterf
.type glTexParameterf,%function
glTexParameterf:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#408]
1: .word gl_table-(0b+8)
.size glTexParameterf,.-glTexParameterf
.globl glTexParameterfv
.type glTexParameterfv,%function
glTexParameterfv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#412]
1: .word gl_table-(0b+8)
.size glTexParameterfv,.-glTexParameterfv
.globl glTexParameteri
.type glTexParameteri,%function
glTexParameteri:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#416]
1: .word gl_table-(0b+8)
.size glTexParameteri,.-glTexParameteri
.globl glTexParameteriv
.type glTexParameteriv,%function
glTexParameteriv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#420]
1: .word gl_table-(0b+8)
.size glTexParameteriv,.-glTexParameteriv
.globl glTexSubImage2D
.type glTexSubImage2D,%function
glTexSubImage2D:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#424]
1: .word gl_table-(0b+8)
.size glTexSubImage2D,.-glTexSubImage2D
.globl glUniform1f
.type glUniform1f,%function
glUniform1f:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#428]
1: .word gl_table-(0b+8)
.size glUniform1f,.-glUniform1f
.globl glUniform1fv
.type glUniform1fv,%function
glUniform1fv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#432]
1: .word gl_table-(0b+8)
.size glUniform1fv,.-glUniform1fv
.globl glUniform1i
.type glUniform1i,%function
glUniform1i:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#436]
1: .word gl_table-(0b+8)
.size glUniform1i,.-glUniform1i
.globl glUniform1iv
.type glUniform1iv,%function
glUniform1iv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#440]
1: .word gl_table-(0b+8)
.size glUniform1iv,.-glUniform1iv
.globl glUniform2f
.type glUniform2f,%function
glUniform2f:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#444]
1: .word gl_table-(0b+8)
.size glUniform2f,.-glUniform2f
.globl glUniform2fv
.type glUniform2fv,%function
glUniform2fv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#448]
1: .word gl_table-(0b+8)
.size glUniform2fv,.-glUniform2fv
.globl glUniform2i
.type glUniform2i,%function
glUniform2i:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#452]
1: .word gl_table-(0b+8)
.size glUniform2i,.-glUniform2i
.globl glUniform2iv
.type glUniform2iv,%function
glUniform2iv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#456]
1: .word gl_table-(0b+8)
.size glUniform2iv,.-glUniform2iv
.globl glUniform3f
.type glUniform3f,%function
glUniform3f:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#460]
1: .word gl_table-(0b+8)
.size glUniform3f,.-glUniform3f
.globl glUniform3fv
.type glUniform3fv,%function
glUniform3fv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#464]
1: .word gl_table-(0b+8)
.size glUniform3fv,.-glUniform3fv
.globl glUniform3i
.type glUniform3i,%function
glUniform3i:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#468]
1: .word gl_table-(0b+8)
.size glUniform3i,.-glUniform3i
.globl glUniform3iv
.type glUniform3iv,%function
glUniform3iv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#472]
1: .word gl_table-(0b+8)
.size glUniform3iv,.-glUniform3iv
.globl glUniform4f
.type glUniform4f,%function
glUniform4f:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#476]
1: .word gl_table-(0b+8)
.size glUniform4f,.-glUniform4f
.globl glUniform4fv
.type glUniform4fv,%function
glUniform4fv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#480]
1: .word gl_table-(0b+8)
.size glUniform4fv,.-glUniform4fv
.globl glUniform4i
.type glUniform4i,%function
glUniform4i:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#484]
1: .word gl_table-(0b+8)
.size glUniform4i,.-glUniform4i
.globl glUniform4iv
.type glUniform4iv,%function
glUniform4iv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#488]
1: .word gl_table-(0b+8)
.size glUniform4iv,.-glUniform4iv
.globl glUniformMatrix2fv
.type glUniformMatrix2fv,%function
glUniformMatrix2fv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#492]
1: .word gl_table-(0b+8)
.size glUniformMatrix2fv,.-glUniformMatrix2fv
.globl glUniformMatrix3fv
.type glUniformMatrix3fv,%function
glUniformMatrix3fv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#496]
1: .word gl_table-(0b+8)
.size glUniformMatrix3fv,.-glUniformMatrix3fv
.globl glUniformMatrix4fv
.type glUniformMatrix4fv,%function
glUniformMatrix4fv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#500]
1: .word gl_table-(0b+8)
.size glUniformMatrix4fv,.-glUniformMatrix4fv
.globl glUseProgram
.type glUseProgram,%function
glUseProgram:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#504]
1: .word gl_table-(0b+8)
.size glUseProgram,.-glUseProgram
.globl glValidateProgram
.type glValidateProgram,%function
glValidateProgram:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#508]
1: .word gl_table-(0b+8)
.size glValidateProgram,.-glValidateProgram
.globl glVertexAttrib1f
.type glVertexAttrib1f,%function
glVertexAttrib1f:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#512]
1: .word gl_table-(0b+8)
.size glVertexAttrib1f,.-glVertexAttrib1f
.globl glVertexAttrib1fv
.type glVertexAttrib1fv,%function
glVertexAttrib1fv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#516]
1: .word gl_table-(0b+8)
.size glVertexAttrib1fv,.-glVertexAttrib1fv
.globl glVertexAttrib2f
.type glVertexAttrib2f,%function
glVertexAttrib2f:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#520]
1: .word gl_table-(0b+8)
.size glVertexAttrib2f,.-glVertexAttrib2f
.globl glVertexAttrib2fv
.type glVertexAttrib2fv,%function
glVertexAttrib2fv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#524]
1: .word gl_table-(0b+8)
.size glVertexAttrib2fv,.-glVertexAttrib2fv
.globl glVertexAttrib3f
.type glVertexAttrib3f,%function
glVertexAttrib3f:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#528]
1: .word gl_table-(0b+8)
.size glVertexAttrib3f,.-glVertexAttrib3f
.globl glVertexAttrib3fv
.type glVertexAttrib3fv,%function
glVertexAttrib3fv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#532]
1: .word gl_table-(0b+8)
.size glVertexAttrib3fv,.-glVertexAttrib3fv
.globl glVertexAttrib4f
.type glVertexAttrib4f,%function
glVertexAttrib4f:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#536]
1: .word gl_table-(0b+8)
.size glVertexAttrib4f,.-glVertexAttrib4f
.globl glVertexAttrib4fv
.type glVertexAttrib4fv,%function
glVertexAttrib4fv:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#540]
1: .word gl_table-(0b+8)
.size glVertexAttrib4fv,.-glVertexAttrib4fv
.globl glVertexAttribPointer
.type glVertexAttribPointer,%function
glVertexAttribPointer:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#544]
1: .word gl_table-(0b+8)
.size glVertexAttribPointer,.-glVertexAttribPointer
.globl glViewport
.type glViewport,%function
glViewport:
 ldr ip,1f
0: add ip,pc,ip
 ldr pc,[ip,#548]
1: .word gl_table-(0b+8)
.size glViewport,.-glViewport
