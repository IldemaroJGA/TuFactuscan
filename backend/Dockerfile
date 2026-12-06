# =====================================================================
# TuFactuScan - Imagen Docker del backend (Java 21 + Spring Boot)
#
# Uso (desde la raíz del proyecto, con el resto de servicios):
#   docker compose --profile completo up -d --build
#
# Se construye en dos etapas:
#   1. "compilacion": usa Maven para compilar y empaquetar el .jar.
#   2. Imagen final: solo Java (JRE) y el .jar. No lleva Maven ni el código
#      fuente, así que es más pequeña y expone menos cosas.
# Las imágenes oficiales de Eclipse Temurin existen para x86 y Arm, así que
# la misma imagen sirve en un PC o en un servidor Arm.
# =====================================================================

# ---------- Etapa 1: compilar ----------
FROM maven:3.9-eclipse-temurin-21 AS compilacion
WORKDIR /app

# Primero solo el pom.xml: Docker guarda en caché las dependencias descargadas
# y no las vuelve a bajar si solo cambia el código.
COPY pom.xml .
RUN mvn -q -B dependency:go-offline

COPY src ./src
RUN mvn -q -B -DskipTests package

# ---------- Etapa 2: ejecutar ----------
FROM eclipse-temurin:21-jre
WORKDIR /app

# Usuario sin privilegios: si alguien comprometiera la aplicación, no sería root
RUN useradd --system --uid 1001 tufactuscan \
    && mkdir -p /app/uploads /app/logs \
    && chown -R tufactuscan /app

COPY --from=compilacion /app/target/*.jar app.jar

USER tufactuscan

# Hora de España (fechas de los documentos) y memoria: la JVM usa como máximo
# el 75 % de la memoria que tenga el contenedor.
ENV TZ=Europe/Madrid \
    FICHEROS_CARPETA=/app/uploads \
    LOGS_CARPETA=/app/logs \
    JAVA_OPTS="-XX:MaxRAMPercentage=75"

EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
