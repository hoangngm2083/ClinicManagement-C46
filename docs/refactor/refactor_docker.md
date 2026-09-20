Triển khai Docker cho dự án Spring Boot theo chuẩn production, nhưng tối ưu workflow dev:

* **Dev:** dùng JDK + `docker-compose.dev.yml`, mount source code và Maven cache để build/reload nhanh; hỗ trợ Spring DevTools và **Remote JVM Debug port 5005** để IDE/Code Editor attach debugger.
* **Prod:** dùng **multi-stage Dockerfile**: Maven/JDK build stage → JRE runtime stage; image nhỏ, không chứa source/Maven/tool build, chạy bằng **non-root user**, không expose debugger.
* Không cần build lại image khi sửa code ở dev; ưu tiên source mount + `mvn spring-boot:run`.
* Tách rõ cấu hình Dev/Prod nhưng tránh duplicate Dockerfile không cần thiết.
* Thêm `.dockerignore`, healthcheck nếu phù hợp và cấu hình JVM/environment variables hợp lý.
* Kiểm tra toàn bộ Docker workflow: build, startup, hot reload, remote debug và production image.
* Giữ cấu hình đơn giản, maintainable, không over-engineering.
