FROM nginxinc/nginx-unprivileged:1.29-alpine
COPY nginx/default.conf.template /etc/nginx/templates/default.conf.template
COPY index.html app.js styles.css admin.css /usr/share/nginx/html/
EXPOSE 8080
