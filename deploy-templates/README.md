# user-process-management

![Version: 1.9.10](https://img.shields.io/badge/Version-1.9.10-informational?style=flat-square) ![Type: application](https://img.shields.io/badge/Type-application-informational?style=flat-square) ![AppVersion: 1.9.10](https://img.shields.io/badge/AppVersion-1.9.10-informational?style=flat-square)

Chart for deployng user-process-management

**Homepage:** <EPAM>

## Maintainers

| Name | Email | Url |
| ---- | ------ | --- |
| OSD-DDM |  |  |

## Source Code

* <https://github.com>

## Values

| Key | Type | Default | Description |
|-----|------|---------|-------------|
| auditchecker.enabled | bool | `true` |  |
| auditchecker.image.pullPolicy | string | `"IfNotPresent"` |  |
| auditchecker.image.repository | string | `"busybox"` |  |
| auditchecker.image.tag | float | `1.32` |  |
| auditchecker.securityContext.allowPrivilegeEscalation | bool | `false` |  |
| auditchecker.securityContext.runAsGroup | int | `1000` |  |
| auditchecker.securityContext.runAsNonRoot | bool | `true` |  |
| auditchecker.securityContext.runAsUser | int | `1000` |  |
| clusterName | string | `""` |  |
| config.audit.kafka.schemaRegistryUrl | string | `""` |  |
| config.bpms.url | string | `"http://bpms:8080"` |  |
| config.digital-signature-service.url | string | `"http://digital-signature-service-az:8080"` |  |
| config.dso.url | string | `"https://digital-signature-ops:8080"` |  |
| config.form-submission-validation.url | string | `"http://form-submission-validation:8080"` |  |
| config.platform.security.csrf.enabled | bool | `false` |  |
| config.server.max-http-request-header-size | string | `"16KB"` |  |
| config.tracing.samplingProbability | float | `0.1` |  |
| configMaps.bpGrouping.name | string | `"bp-grouping"` |  |
| container.appConfigMountPath | string | `"/app/config"` |  |
| container.extraEnvVars | string | `""` |  |
| container.extraVolumeMounts | string | `""` |  |
| container.extraVolumes | string | `""` |  |
| container.livenessProbe | string | `"httpGet:\n  path: /actuator/health/liveness\n  port: {{ .Values.container.port }}\n  httpHeaders:\n    - name: traceparent\n      value: 00-0af7651916cd43dd8448eb211c80319c-b9c7c989f97918e1-00\nfailureThreshold: 10\ninitialDelaySeconds: 70\nperiodSeconds: 10\nsuccessThreshold: 1\ntimeoutSeconds: 5\n"` |  |
| container.port | int | `8080` |  |
| container.readinessProbe | string | `"httpGet:\n  path: /actuator/health/readiness\n  port: {{ .Values.container.port }}\n  httpHeaders:\n    - name: traceparent\n      value: 00-0af7651916cd43dd8448eb211c80319c-b9c7c989f97918e1-00\nfailureThreshold: 30\ninitialDelaySeconds: 20\nperiodSeconds: 10\nsuccessThreshold: 1\ntimeoutSeconds: 1\n"` |  |
| container.resources | object | `{}` |  |
| dbchecker.enabled | bool | `true` |  |
| dbchecker.image.pullPolicy | string | `"IfNotPresent"` |  |
| dbchecker.image.repository | string | `"busybox"` |  |
| dbchecker.image.tag | float | `1.32` |  |
| dbchecker.securityContext.allowPrivilegeEscalation | bool | `false` |  |
| dbchecker.securityContext.runAsGroup | int | `1000` |  |
| dbchecker.securityContext.runAsNonRoot | bool | `true` |  |
| dbchecker.securityContext.runAsUser | int | `1000` |  |
| dnsWildcard | string | `"svc.cluster.local"` |  |
| extraTrafficExcludeOutboundPorts | string | `"6379,9093,9092,5432,6380,26379,26380"` |  |
| global.deploymentMode | string | `"development"` |  |
| global.deploymentStrategy | string | `"RollingUpdate"` |  |
| global.imagePullSecrets | list | `[]` |  |
| global.imageRegistry | string | `nil` |  |
| global.supportedLanguages[0] | string | `"en"` |  |
| hpa.enabled | bool | `false` |  |
| hpa.maxReplicas | int | `3` |  |
| hpa.minReplicas | int | `1` |  |
| image.pullPolicy | string | `"IfNotPresent"` |  |
| image.pullSecrets[0] | string | `"regcred"` |  |
| image.repository | string | `"user-process-management"` |  |
| image.tag | string | `"latest"` |  |
| istio.sidecar.enabled | bool | `true` |  |
| istio.sidecar.requestsLimitsEnabled | bool | `true` |  |
| istio.sidecar.resources.limits | object | `{}` |  |
| istio.sidecar.resources.requests | object | `{}` |  |
| kafka.bootstrapServers | string | `""` |  |
| kafka.clusterName | string | `"kafka-cluster"` |  |
| kafka.numPartitions | int | `15` |  |
| kafka.schemaRegistrySecretName | string | `""` |  |
| kafka.secretName | string | `""` |  |
| kafka.ssl.enabled | bool | `true` |  |
| kafka.sslCertType | string | `"PEM"` |  |
| kafkachecker.enabled | bool | `true` |  |
| kafkachecker.image.pullPolicy | string | `"IfNotPresent"` |  |
| kafkachecker.image.repository | string | `"busybox"` |  |
| kafkachecker.image.tag | float | `1.32` |  |
| kafkachecker.securityContext.allowPrivilegeEscalation | bool | `false` |  |
| kafkachecker.securityContext.runAsGroup | int | `1000` |  |
| kafkachecker.securityContext.runAsNonRoot | bool | `true` |  |
| kafkachecker.securityContext.runAsUser | int | `1000` |  |
| keycloak.certificatesEndpoint | string | `"/protocol/openid-connect/certs"` |  |
| keycloak.externalTaskUser.clientId | string | `"external-task-user"` |  |
| keycloak.externalTaskUser.secretName | string | `"keycloak-client-external-task-user-realm-admin-secret"` |  |
| keycloak.realms.admin | string | `"admin"` |  |
| keycloak.realms.mygov-biz | string | `"mygov-biz-portal"` |  |
| keycloak.url | string | `""` |  |
| language | string | `"uk"` |  |
| monitoring.namespace | string | `"monitoring"` |  |
| otelExporter.endpoint | string | `"http://jaeger-collector.opentelemetry-operator:4318/v1/traces"` |  |
| postgres.appSecretName | string | `"postgresql-app-secrets"` |  |
| postgres.database | string | `"process_history"` |  |
| postgres.databaseOverwrite | string | `""` |  |
| postgres.host | string | `""` |  |
| postgres.integrationSecretName | string | `"postgresql-connection-details"` |  |
| postgres.port | string | `""` |  |
| prometheus.endpoints[0].port | string | `"{{ .Values.service.port }}"` |  |
| prometheus.endpoints[0].scrapePath | string | `"/actuator/prometheus-text"` |  |
| replicas | string | `""` |  |
| service.port | int | `8080` |  |
| service.type | string | `"ClusterIP"` |  |
| serviceAccount.create | bool | `true` |  |
| serviceMonitor.enabled | bool | `false` |  |
| serviceMonitor.interval | string | `"15s"` |  |
| serviceMonitor.kiali.enabled | bool | `false` |  |
| serviceMonitor.kiali.interval | string | `"15s"` |  |
| serviceMonitor.kiali.port | int | `15090` |  |
| serviceMonitor.kiali.scrapePath | string | `"/stats/prometheus"` |  |
| serviceMonitor.scrapePath | string | `"/actuator/prometheus"` |  |
| storage.applicationContext.type | string | `"external"` |  |
| storage.externalContext.service.baseUrl | string | `"http://application-external-context:8080/v1alpha/applications"` |  |