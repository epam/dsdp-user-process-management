# user-process-management

![Version: 1.9.10](https://img.shields.io/badge/Version-1.9.10-informational?style=flat-square) ![Type: application](https://img.shields.io/badge/Type-application-informational?style=flat-square) ![AppVersion: 1.9.10](https://img.shields.io/badge/AppVersion-1.9.10-informational?style=flat-square)

Chart for deployng user-process-management

**Homepage:** <https://github.com/epam/dsdp-user-process-management>

## Maintainers

| Name | Email | Url |
| ---- | ------ | --- |
| DEV Team |  |  |

## Source Code

* <https://github.com/epam/dsdp-user-process-management>

## Values

| Key | Type | Default | Description |
|-----|------|---------|-------------|
| certificate.issuerName | string | `""` |  |
| certificate.kafka.enabled | bool | `false` |  |
| certificate.postgres.enabled | bool | `false` |  |
| clusterName | string | `""` |  |
| config.audit.kafka.schemaRegistryUrl | string | `""` |  |
| config.bp-settings-service.url | string | `"http://bp-settings-service:8080"` |  |
| config.bpms.url | string | `"http://bpms:8080"` |  |
| config.completeStepMaxDelay | int | `10000` |  |
| config.delegation.claimPaths | object | `{}` |  |
| config.digital-document-service.url | string | `"http://digital-document-service:8080"` |  |
| config.digital-signature-service.url | string | `"http://digital-signature-service:8080"` |  |
| config.digitalSignature.provider | string | `"nop"` |  |
| config.form-submission-validation.url | string | `"http://form-submission-validation:8080"` |  |
| config.historyLookup.delay | int | `200` |  |
| config.historyLookup.maxRetries | int | `0` |  |
| config.platform.security.csrf.enabled | bool | `true` |  |
| config.server.max-http-request-header-size | string | `"16KB"` |  |
| config.spring.cloud.openfeign.client.config.default.connectTimeout | int | `5000` |  |
| config.spring.cloud.openfeign.client.config.default.readTimeout | int | `30000` |  |
| config.spring.cloud.openfeign.httpclient.hc5.enabled | bool | `true` |  |
| config.spring.cloud.openfeign.httpclient.maxConnections | int | `200` |  |
| config.spring.cloud.openfeign.httpclient.maxConnectionsPerRoute | int | `50` |  |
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
| dnsWildcard | string | `"svc.cluster.local"` |  |
| extraTrafficExcludeOutboundPorts | string | `""` |  |
| global.deploymentMode | string | `nil` |  |
| global.deploymentStrategy | string | `"RollingUpdate"` |  |
| global.drdp.enabled | bool | `false` |  |
| global.imagePullSecrets | list | `[]` |  |
| global.imageRegistry | string | `nil` |  |
| global.language | string | `""` | Default locale; two-letter code, e.g. uk / az / en. Set per environment. |
| global.supportedLanguages | list | `[]` | Supported locales; two-letter codes, e.g. uk / az / en. Set per environment. |
| hpa.enabled | bool | `false` |  |
| hpa.maxReplicas | int | `3` |  |
| hpa.minReplicas | int | `1` |  |
| image.digest | string | `""` |  |
| image.pullPolicy | string | `"IfNotPresent"` |  |
| image.pullSecrets[0] | string | `"regcred"` |  |
| image.repository | string | `"user-process-management"` |  |
| image.tag | string | `"latest"` |  |
| istio.sidecar.enabled | bool | `true` |  |
| istio.sidecar.requestsLimitsEnabled | bool | `true` |  |
| istio.sidecar.resources.limits | object | `{}` |  |
| istio.sidecar.resources.requests | object | `{}` |  |
| jaegerTracing.enabled | bool | `false` |  |
| kafka.bootstrapServers | string | `""` |  |
| kafka.clusterName | string | `"kafka-cluster"` |  |
| kafka.numPartitions | int | `15` |  |
| kafka.schemaRegistrySecretName | string | `""` |  |
| kafka.secretName | string | `""` |  |
| kafka.ssl.enabled | bool | `true` |  |
| kafka.sslCertType | string | `"PEM"` |  |
| keycloak.certificatesEndpoint | string | `"/protocol/openid-connect/certs"` |  |
| keycloak.externalTaskUser.clientId | string | `"external-task-user"` |  |
| keycloak.externalTaskUser.secretName | string | `"keycloak-client-external-task-user-realm-admin-secret"` |  |
| keycloak.realms.admin | string | `"admin"` |  |
| keycloak.realms.mygov-biz | string | `"mygov-biz-portal"` |  |
| keycloak.realms.officerPortal | string | `"officer-portal"` |  |
| keycloak.url | string | `""` |  |
| logLevel | string | `"info"` |  |
| monitoring.namespace | string | `"monitoring"` |  |
| networkPolicy.enabled | bool | `true` |  |
| networkPolicy.extraIngressFrom | list | `[]` |  |
| networkPolicy.ingressFrom[0].podSelector.matchLabels."app.kubernetes.io/name" | string | `"kong"` |  |
| otelExporter.endpoint | string | `"http://jaeger-collector.opentelemetry-operator:4318/v1/traces"` |  |
| podSecurityContext.fsGroup | int | `1000` |  |
| podSecurityContext.runAsGroup | int | `1000` |  |
| podSecurityContext.runAsNonRoot | bool | `true` |  |
| podSecurityContext.runAsUser | int | `1000` |  |
| postgres.appSecretName | string | `"postgresql-app-secrets"` |  |
| postgres.database | string | `"process_history"` |  |
| postgres.databaseOverwrite | string | `""` |  |
| postgres.host | string | `""` |  |
| postgres.integrationSecretName | string | `"postgresql-connection-details"` |  |
| postgres.port | string | `""` |  |
| postgres.ssl.caFile | string | `"cacert"` |  |
| postgres.ssl.certFile | string | `"cert"` |  |
| postgres.ssl.defaultMode | int | `288` |  |
| postgres.ssl.enabled | bool | `false` |  |
| postgres.ssl.keyFile | string | `"key_der"` |  |
| postgres.ssl.mountPath | string | `"/etc/x509/pg"` |  |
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