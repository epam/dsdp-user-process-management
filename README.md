## User process management service

### Overview

* The main purpose of the user process management service is to provide REST API low-code platform
  to interact with process instances/definitions;
* access to the list of user business processes based on roles and permissions;
* initiation of business processes.

### Usage

#### Prerequisites:

* business-process-management service is configured and running;
* form-submission-validation service is configured and running.

#### Deploying document reference validation

1. Deploy form-submission-validation with the updated response contract and wait for its rollout to finish.
2. Verify that a successful `POST /api/form-submissions/{formKey}/validate` returns a `documentReferences` array. A form without attachments should return an empty array.
3. Deploy the updated user-process-management. If rolling back both services, roll back user-process-management first.

This order enables document checks as soon as the updated consumer starts. The consumer skips document checks when the validator response omits the array.

#### Run application:

* `java -jar <file-name>.jar`

### Local installation on Docker

#### Prerequisites

1. Installed [Java OpenJDK 21](https://openjdk.org/install/), [Maven](https://maven.apache.org/)
   and [Docker](https://www.docker.com/).
2. Maven is configured to use Nexus repository with all needed dependencies.

#### Quick installation

1. Build the service
    ```shell
    mvn package
    ```
2. You can mock necessary services using wiremock,
   add wiremock container configuration to docker-compose.yml file, example:
   ```shell
   business-process-management-mock:
   image: holomekc/wiremock-gui:3.13.98
   container_name: business-process-management-mock
   ports:
   - "8300:8080"
   ```
   Mock every request that will be needed using Wiremock UI:
   (http://localhost:8300/__admin/webapp/mappings)
3. Run Docker-compose in docker-local folder
    ```shell
    docker-compose up -d
   ```
4. Run spring boot application using 'local' profile:
   * `mvn spring-boot:run -Drun.profiles=local` OR using appropriate functions of your IDE;
   * `application-local.yml` - configuration file for local profile.
5. The application will be available on: http://localhost:8085/openapi

### Installation in Minikube

#### Prerequisites

1. Installed [Java OpenJDK 21](https://openjdk.org/install/), [Maven](https://maven.apache.org/)
   and [Minikube](https://minikube.sigs.k8s.io/docs/).
2. Maven is configured to use Nexus repository with all needed dependencies.
3. On the running minikube cluster installed:
   1. Business-process-management-service (BPMS)
   2. Process-history-service-persistence
   3. [Form-submission-validation-mock](#form-submission-validation-mock-installation)
   4. [BP-grouping](#bp-grouping-installation)

#### Configuring

* Configuration can be changed in user-process-management config-map that is
  described [here](deploy-templates/templates/configmap.yaml) or in
  runtime in minikube dashboard with pod restarting.
* Any jvm attributes can be added to user-process-management deployment in JAVA_OPTS env
  variable [here](minikube-local/values.yaml) or in runtime in minikube dashboard.

#### Form-submission-validation-mock installation
```shell
kubectl apply -f ./minikube-local/form-submission-validation-mock.yml
```

#### BP-Grouping installation
```shell
kubectl apply -f ./minikube-local/form-submission-validation-mock.yml
```

#### User-process-management installing

1. Build the service
    ```shell
    mvn package
    ```
2. Copy the application jar file to root project directory
   ```shell
   mkdir -p target && cp bpm-gateway/target/bpm-gateway-1.0.0-SNAPSHOT.jar target/
   ```
3. Build Docker image:
   ```shell
   minikube image build -t user-process-management:latest .
   ```
   You can check if image is built and exists in Minikube by:
   ```shell
   minikube image ls --format=table
   ```
4. Install user-process-management using Helm:
   ```shell
   helm install user-process-management-local deploy-templates -f ./minikube-local/values.yaml
   ```
   Or if user-process-management-local already installed:
   ```shell
   helm upgrade user-process-management-local deploy-templates -f ./minikube-local/values.yaml
   ```
   In order to uninstall user-process-management-local use:
   ```shell
   helm uninstall user-process-management-local
   ```
   If user-process-management-local is installed and user-process-management image is rebuilt just
   delete user-process-management pod.
5. Deployment health and service logs can be found in Minikube Dashboard:
   ```shell
   minikube dashboard
   ```
   Managing cluster can also be performed here.
6. After service deploying run next:
   ```shell
   kubectl port-forward svc/user-process-management 8085:8080
   ```
   Go to [Swagger](http://localhost:8085/swagger-ui/index.html)

### Test execution

* Tests could be run via maven command:
   * `mvn verify` OR using appropriate functions of your IDE. To
     avoid `The filename or extension is too long` error on Windows, please
     uncomment `<fork>false</fork>` in `spring-boot-maven-plugin` configuration.

### License

The user-process-management is Open Source software released under
the [Apache 2.0 license](https://www.apache.org/licenses/LICENSE-2.0).
