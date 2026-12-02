{{- define "user-process-management.certificate.kafkaSecretName" -}}
{{- printf "%s-client-tls-kafka" (include "user-process-management.name" .) | trunc 63 | trimSuffix "-" -}}
{{- end }}
{{- define "user-process-management.certificate.postgresSecretName" -}}
{{- printf "%s-client-tls-postgres" (include "user-process-management.name" .) | trunc 63 | trimSuffix "-" -}}
{{- end }}
{{/*
Expand the name of the chart.
*/}}
{{- define "user-process-management.name" -}}
{{- default .Chart.Name .Values.nameOverride | trunc 63 | trimSuffix "-" }}
{{- end }}

{{/*
Create chart name and version as used by the chart label.
*/}}
{{- define "user-process-management.chart" -}}
{{- printf "%s-%s" .Chart.Name .Chart.Version | replace "+" "_" | trunc 63 | trimSuffix "-" }}
{{- end }}

{{/*
Common labels
*/}}
{{- define "user-process-management.labels" -}}
helm.sh/chart: {{ include "user-process-management.chart" . }}
{{ include "user-process-management.selectorLabels" . }}
{{- if .Chart.AppVersion }}
app.kubernetes.io/version: {{ .Chart.AppVersion | quote }}
{{- end }}
app.kubernetes.io/managed-by: {{ .Release.Service }}
{{- end }}

{{/*
Selector labels
*/}}
{{- define "user-process-management.selectorLabels" -}}
app.kubernetes.io/name: {{ include "user-process-management.name" . }}
app.kubernetes.io/instance: {{ .Release.Name }}
{{- end }}

{{/*
Create the name of the service account to use
*/}}
{{- define "user-process-management.serviceAccountName" -}}
{{- if .Values.serviceAccount.create }}
{{- default (include "user-process-management.name" .) .Values.serviceAccount.name }}
{{- else }}
{{- default "default" .Values.serviceAccount.name }}
{{- end }}
{{- end }}

{{- define "user-process-management.istioResources" }}
{{- if .Values.istio.sidecar.resources.limits.cpu }}
sidecar.istio.io/proxyCPULimit: {{ .Values.istio.sidecar.resources.limits.cpu | quote }}
{{- end }}
{{- if .Values.istio.sidecar.resources.limits.memory }}
sidecar.istio.io/proxyMemoryLimit: {{ .Values.istio.sidecar.resources.limits.memory | quote }}
{{- end }}
{{- if .Values.istio.sidecar.resources.requests.cpu }}
sidecar.istio.io/proxyCPU: {{ .Values.istio.sidecar.resources.requests.cpu | quote }}
{{- end }}
{{- if .Values.istio.sidecar.resources.requests.memory }}
sidecar.istio.io/proxyMemory: {{ .Values.istio.sidecar.resources.requests.memory | quote }}
{{- end }}
{{- end }}


{{- define "keycloak.urlPrefix" }}
{{- printf "%s%s%s" .Values.keycloak.url "/realms/" .Release.Namespace }}
{{- end }}

{{- define "keycloak.mygov-biz-target-realm" -}}
{{- printf "%s-%s" .Release.Namespace (index .Values "keycloak" "realms" "mygov-biz") }}
{{- end -}}

{{- define "keycloak.externalTaskUserTargetRealm" -}}
{{- printf "%s-%s" .Release.Namespace .Values.keycloak.realms.admin }}
{{- end -}}

{{- define "issuer.mygov-biz" -}}
{{- printf "%s-%s" (include "keycloak.urlPrefix" .) (index .Values "keycloak" "realms" "mygov-biz") -}}
{{- end -}}

{{- define "issuer.officer-portal" -}}
{{- printf "%s-%s" (include "keycloak.urlPrefix" .) .Values.keycloak.realms.officerPortal -}}
{{- end }}

{{- define "jwksUri.mygov-biz" -}}
{{- printf "%s-%s%s" (include "keycloak.urlPrefix" .) (index .Values "keycloak" "realms" "mygov-biz") .Values.keycloak.certificatesEndpoint -}}
{{- end -}}

{{- define "jwksUri.officer-portal" -}}
{{- printf "%s-%s%s" (include "keycloak.urlPrefix" .) .Values.keycloak.realms.officerPortal .Values.keycloak.certificatesEndpoint -}}
{{- end }}

{{- define "traffic.excludeOutboundPorts" }}
{{- $ports := list }}
{{- if .Values.postgres.port }}
{{- $ports = append $ports .Values.postgres.port }}
{{- end }}
{{- if .Values.extraTrafficExcludeOutboundPorts }}
{{- $ports = append $ports .Values.extraTrafficExcludeOutboundPorts }}
{{- end }}
{{- if $ports }}
{{- join "," $ports }}
{{- end }}
{{- end }}

{{- define  "database.name" -}}
{{- if .Values.postgres.databaseOverwrite -}}
{{- .Values.postgres.databaseOverwrite -}}
{{- else -}}
{{- $clusterName := .Values.clusterName | replace "-" "_" -}}
{{- $releaseNameSpace := .Release.Namespace | replace "-" "_" -}}
{{- printf "%s_%s_%s" $clusterName $releaseNameSpace .Values.postgres.database -}}
{{- end -}}
{{- end -}}
