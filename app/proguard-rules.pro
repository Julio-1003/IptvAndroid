# Reglas de R8 propias de la app.
#
# Media3, Coil, OkHttp, coroutines y AndroidX ya incluyen sus propias reglas
# (consumer rules), así que no hace falta añadir nada para ellas.
# El código de la app no usa reflexión ni serialización.
#
# Conservar números de línea en los informes de errores, ocultando el nombre del archivo.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
