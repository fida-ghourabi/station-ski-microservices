# syntax=docker/dockerfile:1

FROM node:24.21.0-bookworm-slim AS build

WORKDIR /app

COPY package.json package-lock.json ./
RUN npm ci

COPY angular.json tsconfig.json tsconfig.app.json ./
COPY src ./src

RUN npm run build

FROM nginx/nginx-unprivileged:1.30.6-alpine-slim

COPY --from=build /app/dist/station-ski-ui/browser/ /usr/share/nginx/html/
COPY nginx.conf.template /etc/nginx/templates/default.conf.template

ENV NGINX_ENVSUBST_FILTER=^API_GATEWAY_KEY$

EXPOSE 8080
