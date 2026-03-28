FROM amazoncorretto:17-al2023
ENV USER_UID=1001 \
    USER_NAME=user-process-management

#hadolint ignore=DL3041
RUN dnf update -y --security \
    && dnf install -y shadow-utils \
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
