FROM amazoncorretto:21-al2023-headless@sha256:5085e890043da2b63af83b0fa7259b90e6687f867db2deed628f1b68c798cadb

ARG AL2023_RELEASE=2023.12.20261117
ENV USER_UID=1001 \
    USER_NAME=user-process-management

#hadolint ignore=DL3041
RUN dnf --releasever="${AL2023_RELEASE}" upgrade -y \
    && dnf --releasever="${AL2023_RELEASE}" install -y shadow-utils \
    && groupadd --gid ${USER_UID} ${USER_NAME} \
    && useradd --uid ${USER_UID} --gid ${USER_NAME} --shell /sbin/nologin --no-create-home ${USER_NAME} \
    && dnf remove -y shadow-utils \
    && dnf clean all \
    && rm -rf /var/cache/dnf

WORKDIR /app
COPY target/*.jar temp/
RUN rm -f temp/*-stubs.jar \
    && mv temp/*.jar ./app.jar \
    && rm -rf temp/
USER ${USER_NAME}
ENTRYPOINT ["/bin/sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
