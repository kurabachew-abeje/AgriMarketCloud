# AgriMarket PHP API

This folder contains the XAMPP backend for the Android app. It uses PHP, MySQL, PDO prepared statements, JSON responses, and bearer sessions.

## Step-by-step local setup

Follow these steps the first time you run AgriMarket. The examples assume the project is at `C:\Users\DELL 7020\AndroidStudioProjects\SmartAgriculturalMarketplace` and XAMPP is installed at `C:\xampp`.

### 1. Start Apache and MySQL

1. Open **XAMPP Control Panel** from the Windows Start menu.
2. On the **Apache** row, click **Start**. Wait until it shows as running (usually highlighted green).
3. On the **MySQL** row, click **Start**. Wait until it shows as running too.
4. Leave the Control Panel open while you work. Apache serves the PHP API; MySQL stores the app data.

If either service will not start, resolve that in XAMPP before continuing. Another program may already be using the same port.

### 2. Copy the backend into XAMPP's web folder

1. In File Explorer, open the project's `backend` folder:
   `C:\Users\DELL 7020\AndroidStudioProjects\SmartAgriculturalMarketplace\backend`
2. Open `C:\xampp\htdocs` in another File Explorer window.
3. Create a folder there named `agrimarket` if it does not already exist.
4. Copy the **contents** of the project's `backend` folder into `C:\xampp\htdocs\agrimarket`.

After copying, check that this file exists:

`C:\xampp\htdocs\agrimarket\api\index.php`

The folder layout matters: the API address below expects `api` directly inside `agrimarket`. If `C:\xampp\htdocs\agrimarket` already contains files, keep them safe and inspect the folder before copying over anything.

### 3. Create the database and tables

1. In a browser on the same computer, open `http://localhost/phpmyadmin` (or click **Admin** on the MySQL row in XAMPP).
2. In phpMyAdmin, choose **Import**. Do not create a database manually first: the SQL file creates and selects the `agrimarket` database itself.
3. Click **Choose File** and select:
   `C:\xampp\htdocs\agrimarket\database\schema.sql`
4. Keep the format set to **SQL**, then click **Import** or **Go** at the bottom of the page.
5. Wait for phpMyAdmin's success message. You should see the `agrimarket` database and tables such as `users`, `products`, `orders`, and `order_items` in the left panel.

This import also adds starter product categories, two sample products, and advisory articles so the app has demonstration data.

If you already imported the earlier AgriMarket schema and want to keep your current users, products, and orders, do **not** import the schema again. In phpMyAdmin, select the existing `agrimarket` database, choose **Import**, and import this additive migration once:

`C:\Users\DELL 7020\AndroidStudioProjects\SmartAgriculturalMarketplace\backend\database\migrations\20261027_messaging_payments_notifications.sql`

It creates only the new tables for chat, payment tracking, refunds, and notifications. It does not delete or replace existing records.

### 4. Check the database connection settings

Open this file in a text editor:

`C:\xampp\htdocs\agrimarket\config.php`

The default settings are for a standard local XAMPP installation: MySQL user `root`, with an empty password. If you changed the MySQL account, update the `username` and `password` values in this PHP file to match. Save it, then keep it private and out of version control. Database credentials belong in this PHP config, never in Android source code.

For this app version, also add these entries inside the returned PHP array in the local `config.php`. Keep the Chapa value in **Test mode** for coursework. Leave callback/return URLs blank for the local emulator.

```php
'chapa_secret_key' => 'YOUR_CHAPA_TEST_PRIVATE_KEY',
'chapa_callback_url' => '',
'chapa_return_url' => '',
'firebase_service_account_path' => 'C:/xampp/private/agrimarket-firebase.json',
'firebase_project_id' => 'agrimarket-ec401',
```

Do not commit `config.php`, place the Firebase service-account JSON under `htdocs`, or put either secret in Android files. Create `C:\xampp\private` if needed and store the JSON there. Apache must be able to read it.

### 5. Create your administrator account

1. Open **Command Prompt** from the Windows Start menu.
2. Paste this command and press Enter:

   `C:\xampp\php\php.exe C:\xampp\htdocs\agrimarket\scripts\create_admin.php`

3. When prompted, enter an admin email, display name, and a password with at least 8 characters. This creates an Admin account. The PHP script stores a password hash in the database, not the original password.
4. Keep the email and password so you can sign in to the app as the administrator.

If the command says the database connection failed, recheck that MySQL is running, the schema import succeeded, and `config.php` has the correct credentials.

### 6. Check that the PHP API is reachable

Open this address in your browser:

`http://localhost/agrimarket/api/health`

A successful response is JSON and includes `service` set to `AgriMarket API` and `database` set to `connected`. If the page cannot be found, check the folder layout from Step 2 and confirm Apache is running. If the database reports an error, recheck Steps 3 and 4.

### 7. Connect the Android emulator to the API

The Android emulator must use `10.0.2.2` to reach the computer's `localhost`.

1. In Android Studio, open the AgriMarket project folder.
2. Open the project's `local.properties` file in the project root. Keep its existing `sdk.dir` line unchanged.
3. Make sure this setting appears on its own line (add it if it is missing):

   ```properties
   agri.apiBaseUrl=http://10.0.2.2/agrimarket/
   ```

4. Save the file and sync Gradle if Android Studio asks.
5. Start an Android emulator, then run the app from Android Studio. Try signing in with the administrator account you created in Step 5.

Do not use `http://localhost/...` in the Android emulator: there, `localhost` refers to the emulator itself, not your computer.

### Sample Farmer account

The imported SQL includes a local demonstration Farmer account:

- Email: `farmer@example.com`
- Password: `AgriFarmerDemo!2026`

Use these credentials only for local coursework demonstrations. Change or remove this seeded account before any non-local deployment. Create your own Admin account with Step 5's setup script.

### Using a physical Android phone

The `10.0.2.2` address is for the Android emulator; it will not point a physical phone to your computer. For a phone, prefer a trusted HTTPS server address. For local development, the phone and computer must be on the same network; use the computer's network address and allow only that exact development host in `app/src/main/res/xml/network_security_config.xml`. The current app policy permits cleartext HTTP only to `10.0.2.2`, so a phone needs that additional network-policy setup and a new app build.

### Uploading product photos

1. Sign in to the Android app as a Farmer and open **Farm**.
2. Choose **Add product** or edit one of your listings.
3. In **Product photo**, tap **Choose from files** to pick an existing image, or **Take a picture** to use the camera.
4. Save the listing. The app reduces the photo size before upload; the API accepts JPG, PNG, or WebP photos up to 5 MB.
5. The backend saves photos under `backend/uploads/products` with generated filenames and stores only the relative image path in MySQL. The app loads the image from the same XAMPP site as the API.

When copying an updated backend to XAMPP, also copy `backend/uploads/.htaccess`. PHP creates the `uploads/products` folder the first time a photo is saved. Keep uploaded photos out of version control; the project `.gitignore` excludes that folder. If Apache cannot save photos, check that the XAMPP web server account can write to `C:\xampp\htdocs\agrimarket\uploads`.

To verify the feature locally, add a listing with a file-picked image and another with a camera photo, then open the marketplace and check that both photos appear. Edit one listing and replace its photo to confirm the old image is no longer used.
## Messaging, online payment, and notifications

### Buyer and farmer chat

- Buyers open a product and tap **Message this farmer**. The conversation is tied to that listing.
- Farmers open **Profile → Messages** to reply; buyers can return there to continue the conversation.
- Messages are saved in MySQL and refresh about every 2.5 seconds while a chat is open. This is near-real-time polling, not a WebSocket connection.
- The server checks that the signed-in account is one of the two participants before it can read or send messages.

### Chapa checkout (test mode)

1. Create/sign in to a Chapa merchant account and select **Test mode**.
2. Copy the **private test key** from the Chapa dashboard into the local `config.php` value `chapa_secret_key`. Never put it in the Android app or share it in chat.
3. Rebuild/run the Android app. In **Cart**, tap **Pay ETB … securely**. AgriMarket opens Chapa's hosted checkout page.
4. Return to AgriMarket and tap **I paid — verify securely**. The app asks the PHP server to check the transaction with Chapa; a browser return alone never marks an order paid.
5. Only verified paid orders appear in a farmer's order list. If a farmer rejects a paid order, the backend requests a refund for that farmer's part of the multi-farmer cart and shows when it is processing.

The payment API uses a server-side key, request idempotency, amount/currency/reference matching, and server-side verification. Start with test mode and test the full flow before using any live account or real payments. An empty Chapa key intentionally leaves checkout unavailable.

### Push and in-app notifications

1. The Android project is linked to the existing Firebase project through `google-services.json`. In Firebase Console, make sure **Cloud Messaging** is enabled.
2. In Firebase project settings, create a service account key for the Firebase Admin SDK. Save the JSON file outside `C:\xampp\htdocs`, for example `C:\xampp\private\agrimarket-firebase.json`.
3. Set `firebase_service_account_path` and `firebase_project_id` in the private `config.php`. The service-account file is private and must not be committed.
4. Sign in to the Android app, then open **Profile → Notifications** and allow notifications on Android 13 or later.

The app also keeps notification history in **Profile → Notifications**. Chat, verified payment, and order-status changes create in-app notifications. Firebase push delivery is best effort; a push connection problem does not undo the message or order update. Push credentials can be left blank during UI-only work, but then only in-app history is available.

For an Android emulator using local XAMPP, polling, chat, and in-app notifications work through `10.0.2.2`. Firebase push requires outbound internet access. For a physical phone or deployed service, use HTTPS and an externally reachable API. Do not use a Chapa live key with the local coursework database.

Chapa references: [hosted checkout](https://docs.chapa.global/docs/v2/integrations/accept-payment), [payment verification](https://docs.chapa.global/docs/v2/integrations/verify-payment), and [refunds](https://docs.chapa.global/docs/v2/refunds/refunds). Firebase references: [Android setup](https://firebase.google.com/docs/android/setup), [FCM Android setup](https://firebase.google.com/docs/cloud-messaging/android/get-started), and [FCM Admin sending](https://firebase.google.com/docs/cloud-messaging/send/admin-sdk).

## Roles and business rules

- New accounts can register as Buyers or Farmers. Admin accounts are created by an existing administrator or the local setup script.
- Farmers can change only their own listings and can respond only to orders containing their products.
- Buyers see only their own orders. Admin endpoints check the role on every request.
- New Android checkouts reserve stock while payment is pending. Farmers see only verified paid orders. Rejecting a paid order requests a refund before the order is changed; the stock is restored once.
- One cart can include products from several farmers; the API creates one order per farmer.
- A category with products cannot be deleted. Products in an existing order remain in order history.
- Session tokens expire after seven days. Logout revokes the server session and the app clears its DataStore session.

## API routes

- `POST api/auth/register`, `POST api/auth/login`, `POST api/auth/logout`, `GET/PATCH api/profile`
- `GET/POST api/products`, `GET/PUT/DELETE api/products/{id}`
- `GET/POST api/categories`, `PUT/DELETE api/categories/{id}`
- `GET api/orders`, `PATCH api/orders/{id}`; buyers check out through `POST api/payments/checkout` and verify through `POST api/payments/{id}/verify`
- `POST api/conversations`, `GET api/conversations`, `GET/POST api/conversations/{id}/messages`
- `GET api/notifications`, `PATCH api/notifications/{id}`, `POST api/notifications/token`
- `GET/POST api/advisory`, `PUT/DELETE api/advisory/{id}`
- `GET api/dashboard`, `GET/POST api/users`, `PATCH api/users/{id}`

All responses use `{ "success": true|false, "data": ..., "message": "..." }`. Protected requests use `Authorization: Bearer <token>`. PHP validates inputs and role ownership; every SQL value from a request is passed through a PDO prepared statement.
