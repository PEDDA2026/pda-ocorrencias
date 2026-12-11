# Imagem local do tippecanoe (não há imagem oficial publicada).
# Compila a versão indicada do repositório oficial github.com/felt/tippecanoe.
FROM alpine:3.20 AS build
ARG VERSAO=2.79.0
RUN apk add --no-cache build-base sqlite-dev zlib-dev git bash \
 && git clone --depth 1 --branch ${VERSAO} https://github.com/felt/tippecanoe /src \
 && make -C /src -j"$(nproc)" && make -C /src install

FROM alpine:3.20
RUN apk add --no-cache libstdc++ libgcc sqlite-libs zlib
COPY --from=build /usr/local/bin/tippecanoe* /usr/local/bin/tile-join /usr/local/bin/
WORKDIR /dados
ENTRYPOINT ["tippecanoe"]
