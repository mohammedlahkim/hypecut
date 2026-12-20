# The HYPECLUTCH backend, for a server. Built by deploy/compose.yml.

# ---- 1. build the application (Java 25 + Maven) ----
FROM eclipse-temurin:25-jdk AS build
WORKDIR /src
COPY .mvn .mvn
COPY mvnw pom.xml ./
# mvnw may come from a Windows checkout with CRLF line ends
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw -B -q dependency:go-offline
COPY src src
RUN ./mvnw -B -q package -DskipTests && cp target/*.jar /app.jar

# ---- 2. FFmpeg with whisper (the captions) ----
# No ready-made Linux FFmpeg has the whisper filter yet: built here once, kept in Docker's cache afterwards.
FROM eclipse-temurin:25-jre AS ffmpeg
ARG WHISPER_VERSION=v1.9.6
ARG FFMPEG_VERSION=9.1
RUN apt-get update \
 && apt-get install -y --no-install-recommends build-essential cmake git nasm pkg-config curl xz-utils ca-certificates \
      libass-dev libx264-dev
RUN git clone --depth 1 --branch "${WHISPER_VERSION}" https://github.com/ggml-org/whisper.cpp /tmp/whisper \
 && cmake -S /tmp/whisper -B /tmp/whisper/build -DCMAKE_BUILD_TYPE=Release -DCMAKE_INSTALL_PREFIX=/opt/ff \
      -DBUILD_SHARED_LIBS=ON -DGGML_NATIVE=OFF -DWHISPER_BUILD_EXAMPLES=OFF -DWHISPER_BUILD_TESTS=OFF -DWHISPER_BUILD_SERVER=OFF \
 && cmake --build /tmp/whisper/build -j"$(nproc)" && cmake --install /tmp/whisper/build
RUN curl -fsSL "https://ffmpeg.org/releases/ffmpeg-${FFMPEG_VERSION}.tar.xz" | tar -xJ -C /tmp \
 && cd "/tmp/ffmpeg-${FFMPEG_VERSION}" \
 && PKG_CONFIG_PATH=/opt/ff/lib/pkgconfig:/opt/ff/lib64/pkgconfig ./configure --prefix=/opt/ff --enable-gpl \
      --enable-libx264 --enable-libass --enable-whisper --disable-doc --disable-ffplay --disable-debug \
      --extra-ldflags="-Wl,-rpath,/opt/ff/lib:/opt/ff/lib64" \
 && make -j"$(nproc)" && make install

# ---- 3. what runs on the server ----
FROM eclipse-temurin:25-jre
# fontconfig + Liberation: the captions ask for "Arial", Liberation Sans has the same shapes and sizes.
RUN apt-get update \
 && apt-get install -y --no-install-recommends curl fontconfig fonts-liberation libgomp1 \
      $(apt-cache search --names-only '^(libass[0-9]+|libx264-[0-9]+)$' | cut -d' ' -f1) \
 && rm -rf /var/lib/apt/lists/*
COPY --from=ffmpeg /opt/ff /opt/ff
RUN echo /opt/ff/lib > /etc/ld.so.conf.d/ffmpeg.conf && ldconfig \
 && ln -s /opt/ff/bin/ffmpeg /usr/local/bin/ffmpeg && ln -s /opt/ff/bin/ffprobe /usr/local/bin/ffprobe \
 && ffmpeg -hide_banner -filters | grep -q whisper \
 && ffmpeg -hide_banner -encoders | grep -q libx264 \
 && ffmpeg -hide_banner -filters | grep -q ' ass ' \
 && fc-match Arial | grep -q Liberation

RUN useradd --system --uid 10001 --home /app hypeclutch \
 && mkdir -p /data/clips /data/sessions /data/models \
 && chown -R hypeclutch /data
COPY --from=build /app.jar /app/app.jar

# Empty videos folder = no shared folder of recordings on a server (see VideoLibrary).
ENV HYPECUT_VIDEOS_DIR="" \
    HYPECUT_CLIPS_DIR=/data/clips \
    HYPECUT_CAPTION_MODEL=/data/models/ggml-small.bin \
    HYPECUT_SESSIONS_DIR=/data/sessions \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70"
USER hypeclutch
WORKDIR /app
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=90s CMD curl -fs http://localhost:8080/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
