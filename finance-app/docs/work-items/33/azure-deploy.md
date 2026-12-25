# Azure App Service deployment instructions

## Prerequisites
- Azure subscription
- Azure CLI (az) logged in
- Java 17 or 21
- Maven

## 1. Build the JAR
```bash
cd finance-app
mvn clean package -DskipTests
```
The JAR is in target/finance-app-*.jar.

## 2. Create the App Service
```bash
az group create --name finance-app-rg --location westeurope

az appservice plan create \
  --name finance-app-plan \
  --resource-group finance-app-rg \
  --sku B1 \
  --is-linux

az webapp create \
  --name finance-app-unique-name \
  --resource-group finance-app-rg \
  --plan finance-app-plan \
  --runtime "JAVA:17-java17"
```

## 3. Configure application settings (externalised config)
```bash
az webapp config appsettings set \
  --name finance-app-unique-name \
  --resource-group finance-app-rg \
  --settings \
    ADMIN_PASSWORD="your-secure-password" \
    MAPPING_FILE="/home/site/wwwroot/data/mapping.json" \
    finance.storage.users-file="/home/site/wwwroot/data/users.csv" \
    finance.storage.accounts-file="/home/site/wwwroot/data/accounts.csv" \
    finance.storage.ibkr-data-dir="/home/site/wwwroot/data" \
    finance.storage.fx-rates-file="/home/site/wwwroot/data/fx-rates.json" \
    finance.storage.fx-pairs-file="/home/site/wwwroot/data/FxRates.yaml"
```

For persistent storage, mount an Azure Files share to /home/site/wwwroot/data (or another path) via the portal or CLI.

## 4. Deploy the JAR
```bash
az webapp deploy \
  --name finance-app-unique-name \
  --resource-group finance-app-rg \
  --src-path target/finance-app-*.jar \
  --type jar
```

## 5. Restrict access (recommended)
- Portal → App Service → Authentication → Add identity provider (Microsoft) → Restrict access to authenticated users only.
- Or use Access Restrictions to allow only your IP.

## 6. Verify
```bash
curl https://finance-app-unique-name.azurewebsites.net/api/dashboard
# Should redirect to login (or return 401/302) when unauthenticated
```

The Android app can then call https://finance-app-unique-name.azurewebsites.net/api/dashboard.
