#!/bin/bash

# Configuration
BASE_URL="http://localhost/api"
DIR="$(dirname "$0")"

# Colors
GREEN='\033[0;32m'
RED='\033[0;31m'
NC='\033[0m'

echo "Starting CSV Import Demo..."

# Helper function to check command status
check_status() {
    if [ $? -eq 0 ]; then
        echo -e "${GREEN}Success${NC}"
    else
        echo -e "${RED}Failed${NC}"
        exit 1
    fi
}

json_extract() {
    python3 -c "import sys, json; data=json.load(sys.stdin); print(data$1)" 2>/dev/null
}

# 1. Get Department ID
echo "Fetching a Department ID..."
DEPT_RESPONSE=$(curl -s "$BASE_URL/department?size=1")
# Extract content[0].id. If error, it might print nothing or fail.
DEPT_ID=$(echo "$DEPT_RESPONSE" | json_extract "['content'][0]['id']")

if [ "$DEPT_ID" == "" ] || [ "$DEPT_ID" == "None" ]; then
    echo -e "${RED}Could not find any department. Please ensure StaffService is running and has data.${NC}"
    # echo "Response: $DEPT_RESPONSE"
    exit 1
fi
echo "Using Department ID: $DEPT_ID"

# 2. Prepare Medical Service CSV
echo "Creating medical_service_create.csv..."
sed "s/{{DEPARTMENT_ID}}/$DEPT_ID/g" "$DIR/medical_service_create_template.csv" > "$DIR/medical_service_create.csv"
check_status

# 3. Upload CSV
echo "Uploading medical_service_create.csv..."
# Note: Ensure @ file path is correct
UPLOAD_RES=$(curl -s -X POST -H "Content-Type: multipart/form-data" -F "file=@$DIR/medical_service_create.csv" "$BASE_URL/files/upload")
CSV_URL=$(echo "$UPLOAD_RES" | json_extract "['url']")
echo "Uploaded CSV URL: $CSV_URL"

if [ "$CSV_URL" == "" ] || [ "$CSV_URL" == "None" ]; then
    echo -e "${RED}Failed to upload CSV.${NC}"
    echo "Response: $UPLOAD_RES"
    exit 1
fi

# 4. Import Medical Service
echo "Starting Medical Service Import..."
IMPORT_RES=$(curl -s -X POST -H "Content-Type: application/json" -d "{\"csvUrl\":\"$CSV_URL\"}" "$BASE_URL/medical-service/import")
BULK_ID=$(echo "$IMPORT_RES" | json_extract "['bulkId']")
echo "Bulk ID: $BULK_ID"

# 5. Wait for completion
echo "Waiting for import to complete..."
while true; do
    STATUS_RES=$(curl -s "$BASE_URL/medical-service/import/$BULK_ID")
    STATUS=$(echo "$STATUS_RES" | json_extract "['status']")
    echo "Status: $STATUS"
    if [ "$STATUS" == "COMPLETED" ]; then
        break
    elif [ "$STATUS" == "FAILED" ]; then
        echo -e "${RED}Import Failed.${NC}"
        echo "$STATUS_RES"
        exit 1
    elif [ "$STATUS" == "" ]; then
        echo "Error checking status"
        exit 1
    fi
    sleep 2
done

# 6. Get Created Service IDs
echo "Fetching created services..."
sleep 2 # Wait for eventual consistency/query update
# URL encode spaces: Demo%20Service%20Import
SERVICES_RES=$(curl -s "$BASE_URL/medical-service?keyword=Demo%20Service%20Import")
SVC_ID1=$(echo "$SERVICES_RES" | json_extract "['content'][0]['medicalServiceId']")
SVC_ID2=$(echo "$SERVICES_RES" | json_extract "['content'][1]['medicalServiceId']")

echo "Found Service IDs: $SVC_ID1, $SVC_ID2"

if [ "$SVC_ID1" == "" ] || [ "$SVC_ID1" == "None" ]; then
     echo -e "${RED}Could not find created services.${NC}"
     echo "Response: $SERVICES_RES"
     exit 1
fi

# 7. Create Service Update CSV
echo "Creating medical_service_update.csv..."
echo "id,name,processingPriority,description,departmentId,formTemplate" > "$DIR/medical_service_update.csv"
echo "$SVC_ID1,Demo Service Import 1 Updated,5,Updated Description 1,$DEPT_ID," >> "$DIR/medical_service_update.csv"
echo "$SVC_ID2,Demo Service Import 2 Updated,5,Updated Description 2,$DEPT_ID," >> "$DIR/medical_service_update.csv"

# 8. Upload & Import Service Update
echo "Uploading and Importing Service Update..."
UPLOAD_RES_UPD=$(curl -s -X POST -H "Content-Type: multipart/form-data" -F "file=@$DIR/medical_service_update.csv" "$BASE_URL/files/upload")
CSV_URL_UPD=$(echo "$UPLOAD_RES_UPD" | json_extract "['url']")
echo "Update CSV URL: $CSV_URL_UPD"

if [ "$CSV_URL_UPD" == "" ]; then
     echo "Failed upload update csv"
     exit 1
fi

IMPORT_RES_UPD=$(curl -s -X POST -H "Content-Type: application/json" -d "{\"csvUrl\":\"$CSV_URL_UPD\"}" "$BASE_URL/medical-service/import")
BULK_ID_UPD=$(echo "$IMPORT_RES_UPD" | json_extract "['bulkId']")
echo "Update Bulk ID: $BULK_ID_UPD"

# Wait for Update
while true; do
    STATUS_RES=$(curl -s "$BASE_URL/medical-service/import/$BULK_ID_UPD")
    STATUS=$(echo "$STATUS_RES" | json_extract "['status']")
    echo "Update Status: $STATUS"
    if [ "$STATUS" == "COMPLETED" ]; then
        echo "Service Update COMPLETED"
        break
    fi
    sleep 1
done

# 9. Prepare Medical Package CSV
echo "Creating medical_package_create.csv..."
# Join service IDs with comma
SERVICE_IDS="$SVC_ID1,$SVC_ID2"
# Replace needs to handle the quotes carefully if needed.
# Template: ...,"{{SERVICE_IDS}}",...
sed "s/{{SERVICE_IDS}}/$SERVICE_IDS/g" "$DIR/medical_package_create_template.csv" > "$DIR/medical_package_create.csv"

# 10. Upload & Import Package
echo "Uploading medical_package_create.csv..."
UPLOAD_RES_PKG=$(curl -s -X POST -H "Content-Type: multipart/form-data" -F "file=@$DIR/medical_package_create.csv" "$BASE_URL/files/upload")
CSV_URL_PKG=$(echo "$UPLOAD_RES_PKG" | json_extract "['url']")
echo "Package CSV URL: $CSV_URL_PKG"

if [ "$CSV_URL_PKG" == "" ]; then echo "Failed pkg upload"; exit 1; fi

echo "Starting Medical Package Import..."
IMPORT_RES_PKG=$(curl -s -X POST -H "Content-Type: application/json" -d "{\"csvUrl\":\"$CSV_URL_PKG\"}" "$BASE_URL/medical-package/import")
BULK_ID_PKG=$(echo "$IMPORT_RES_PKG" | json_extract "['bulkId']")
echo "Package Bulk ID: $BULK_ID_PKG"

# Wait for Package
while true; do
    STATUS_RES=$(curl -s "$BASE_URL/medical-package/import/$BULK_ID_PKG")
    STATUS=$(echo "$STATUS_RES" | json_extract "['status']")
    echo "Package Status: $STATUS"
    if [ "$STATUS" == "COMPLETED" ]; then
        echo "Package Import COMPLETED"
        break
    fi
     if [ "$STATUS" == "FAILED" ]; then
        echo -e "${RED}Package Import Failed.${NC}"
        # Print error details
        RESULT_CSV=$(echo "$STATUS_RES" | json_extract "['resultCsvUrl']")
        echo "Error CSV: $RESULT_CSV"
        exit 1
    fi
    sleep 1
done

# 11. Get Package ID and Update Price
echo "Fetching created package..."
sleep 2
PKG_RES=$(curl -s "$BASE_URL/medical-package?keyword=Demo%20Package%20Import")
PKG_ID=$(echo "$PKG_RES" | json_extract "['content'][0]['medicalPackageId']")
echo "Found Package ID: $PKG_ID"

if [ "$PKG_ID" == "" ] || [ "$PKG_ID" == "None" ]; then
    echo "Failed to find created package"
    exit 1
fi

echo "Creating medical_package_update_price.csv..."
echo "id,name,description,serviceIds,price,image" > "$DIR/medical_package_update_price.csv"
echo "$PKG_ID,,,,999999," >> "$DIR/medical_package_update_price.csv"

echo "Uploading and Importing Package Price Update..."
UPLOAD_RES_PUPD=$(curl -s -X POST -H "Content-Type: multipart/form-data" -F "file=@$DIR/medical_package_update_price.csv" "$BASE_URL/files/upload")
CSV_URL_PUPD=$(echo "$UPLOAD_RES_PUPD" | json_extract "['url']")

IMPORT_RES_PUPD=$(curl -s -X POST -H "Content-Type: application/json" -d "{\"csvUrl\":\"$CSV_URL_PUPD\"}" "$BASE_URL/medical-package/import")
BULK_ID_PUPD=$(echo "$IMPORT_RES_PUPD" | json_extract "['bulkId']")
echo "Price Update Bulk ID: $BULK_ID_PUPD"

while true; do
    STATUS_RES=$(curl -s "$BASE_URL/medical-package/import/$BULK_ID_PUPD")
    STATUS=$(echo "$STATUS_RES" | json_extract "['status']")
    echo "Price Update Status: $STATUS"
    if [ "$STATUS" == "COMPLETED" ]; then
        echo "Package Price Update COMPLETED"
        break
    fi
    sleep 1
done

echo -e "${GREEN}Demo Completed Successfully!${NC}"
