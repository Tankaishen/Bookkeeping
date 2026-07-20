# Stage 1: Build frontend
FROM node:18-alpine AS frontend-builder
WORKDIR /app/web
COPY web/package.json web/package-lock.json ./
RUN npm ci --silent
COPY web/ ./
RUN npm run build

# Stage 2: Build backend
FROM golang:1.21-alpine AS backend-builder
WORKDIR /app/server
COPY server/go.mod server/go.sum ./
RUN go mod download
COPY server/ ./
RUN CGO_ENABLED=0 GOOS=linux go build -o /app/bookkeeping ./cmd/server

# Stage 3: Runtime
FROM alpine:3.19
RUN apk --no-cache add ca-certificates tzdata
ENV TZ=Asia/Shanghai

WORKDIR /app/server

COPY --from=backend-builder /app/bookkeeping ./bookkeeping
COPY server/config/config.yaml ./config/config.yaml
COPY --from=frontend-builder /app/web/dist ../web/dist

RUN mkdir -p ./uploads

EXPOSE 8080

CMD ["./bookkeeping"]
