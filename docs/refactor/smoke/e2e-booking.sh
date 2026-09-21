#!/bin/bash
# End-to-end booking saga: run with  docker compose -f infrastructure/docker/docker-compose.yml -f docs/refactor/smoke/docker-compose.smoke.yml up -d
# (fake SMTP = mailpit :8025, gateway :8080). Needs curl on the host.
set -u
GW=http://localhost:8080
j() { grep -o "\"$1\":\"[^\"]*\"" | head -1 | cut -d'"' -f4; }
TOKEN=$(curl -s -X POST $GW/api/auth/login -H 'Content-Type: application/json' -d '{"accountName":"admin","password":"admin123"}' | j token)
A="Authorization: Bearer $TOKEN"; C='Content-Type: application/json'
DEP=$(curl -s $GW/api/department -H "$A" | grep -o '"id":"[^"]*"' | head -1 | cut -d'"' -f4)
echo "department=$DEP"
SVC=$(curl -s -X POST $GW/api/medical-service -H "$A" -H "$C" -d "{\"name\":\"Sieu am E2E\",\"description\":\"e2e\",\"departmentId\":\"$DEP\",\"processingPriority\":1,\"formTemplate\":{\"components\":[]}}" | j medicalServiceId); echo "service=$SVC"
[ -z "$SVC" ] && SVC=$(curl -s $GW/api/medical-service -H "$A" | grep -o '"id":"[^"]*"' | head -1 | cut -d'"' -f4)
PKG=$(curl -s -X POST $GW/api/medical-package -H "$A" -H "$C" -d "{\"name\":\"Goi E2E\",\"description\":\"e2e\",\"serviceIds\":[\"$SVC\"],\"price\":200000,\"image\":\"x.png\"}" | j medicalPackageId); echo "package=$PKG"
sleep 4
DAY=$(date -d "+2 day" +%F)
SLOT=$(curl -s -X POST $GW/api/slot -H "$A" -H "$C" -d "{\"shift\":0,\"date\":\"$DAY\",\"medicalPackageId\":\"$PKG\",\"maxQuantity\":5}" | j slotId); echo "slot=$SLOT"
sleep 3
BOOK=$(curl -s -X POST $GW/api/booking -H "$C" -H "Fingerprint: e2e-$RANDOM" -d "{\"slotId\":\"$SLOT\",\"name\":\"Nguyen Van E2E\",\"email\":\"e2e@example.com\",\"phone\":\"0900000001\"}" | j bookingId); echo "booking=$BOOK"
for i in $(seq 1 20); do sleep 2; M=$(curl -s "http://localhost:8025/api/v1/messages" | grep -o '"Subject":"[^"]*"' | head -3 | tr '\n' ' '); [ -n "$M" ] && break; done
echo "mail subjects: $M"
BODY=$(curl -s "http://localhost:8025/api/v1/message/latest" | sed 's/\u0026/\&/g')
VID=$(echo "$BODY" | grep -o 'verificationId=[0-9a-f-]*' | head -1 | cut -d= -f2); CODE=$(echo "$BODY" | grep -o 'code=[0-9]*' | head -1 | cut -d= -f2)
echo "verificationId=$VID code=$CODE"
echo "status before OTP: $(curl -s $GW/api/booking/$BOOK/status)"
echo "otp confirm -> $(curl -s -o /dev/null -w '%{http_code}' "$GW/api/auth/otp/email?verificationId=$VID&code=$CODE")"
for i in $(seq 1 20); do sleep 2; S=$(curl -s $GW/api/booking/$BOOK/status); echo "$S" | grep -qE "COMPLETED|REJECTED|FAILED" && break; done
echo "final status: $S"
echo "appointments: $(curl -s "$GW/api/appointments" -H "$A" | head -c 400)"
echo "mails now: $(curl -s http://localhost:8025/api/v1/messages | grep -o '"Subject":"[^"]*"' | tr '\n' ' ')"
