# ========== 构建阶段 ==========
FROM node:18-alpine AS build
WORKDIR /app

COPY package.json package-lock.json ./
# 默认使用国内镜像，避免构建时访问 npm registry 超时；可构建参数覆盖
ARG NPM_REGISTRY=https://registry.npmmirror.com
RUN npm ci --registry=${NPM_REGISTRY} --fetch-retries=5 --fetch-timeout=120000

COPY . .
RUN npm run build

# ========== 运行阶段 ==========
FROM nginx:1.27-alpine

COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html

EXPOSE 80
