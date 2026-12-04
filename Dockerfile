# ============================================================================
# RestoSoft - Backend (Spring Boot 3.5.5, Java 21)
# Va en la RAÍZ del repo RestoSoft-API (al lado de la carpeta Restosoftv2/).
#
# Build local:  docker build -t restosoft-backend .
# En Render:    se detecta solo al conectar el repo (runtime Docker).
#
# Imagen final ~300 MB: solo JRE 21 + el jar ejecutable.
# ============================================================================

# ---------- ETAPA 1: compilar con Maven ----------
# Se usa la imagen oficial de Maven (no mvnw): el jar del wrapper
# (.mvn/wrapper/maven-wrapper.jar) está ignorado en .gitignore.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# 1) Primero SOLO el pom.xml: Docker cachea esta capa y las dependencias
#    solo se re-descargan si cambia el pom (no si cambia el código).
COPY Restosoftv2/pom.xml ./pom.xml
RUN mvn -B -q dependency:go-offline

# 2) Código fuente y compilación.
#    -DskipTests: la imagen es para despliegue; los tests corren en local/CI.
COPY Restosoftv2/src ./src
RUN mvn -B -q package -DskipTests

# ---------- ETAPA 2: imagen final ligera ----------
FROM eclipse-temurin:21-jre-jammy

# Zona horaria del restaurante (la JVM la lee del entorno).
ENV TZ=America/Bogota

# Usuario sin privilegios: si alguien compromete la app, no es root
# dentro del contenedor.
RUN useradd --system --create-home --shell /usr/sbin/nologin restosoft \
    && mkdir -p /app/uploads \
    && chown -R restosoft:restosoft /app

WORKDIR /app

# pom.xml tiene <finalName>restosoft</finalName> -> target/restosoft.jar
COPY --from=build /build/target/restosoft.jar /app/app.jar

# Spring binding relajado: APP_UPLOAD_DIR -> propiedad app.upload.dir.
# La usan ArchivoStorageService y MvcConfig para guardar y servir
# las imágenes del plano del restaurante.
ENV APP_UPLOAD_DIR=/app/uploads

USER restosoft

EXPOSE 8080

# --enable-preview es OBLIGATORIO: las clases se compilan con preview
# features (pom.xml, compilerArgs) y la JVM exige la misma flag al arrancar.
#
# MaxRAMPercentage=60 + SerialGC + Xss512k: ajustado para el plan gratuito
# de Render (512 MB de RAM). En local también funciona: son límites,
# no asignaciones fijas.
ENTRYPOINT ["java", "--enable-preview", "-XX:MaxRAMPercentage=60.0", "-XX:+UseSerialGC", "-Xss512k", "-jar", "/app/app.jar"]

# Chequeo básico: el puerto 8080 responde (docker compose lo hereda;
# Render lo ignora y usa sus propios chequeos).
HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=5 \
  CMD bash -c 'exec 3<>/dev/tcp/127.0.0.1/8080' || exit 1
