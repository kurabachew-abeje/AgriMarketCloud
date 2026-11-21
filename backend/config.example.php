<?php
declare(strict_types=1);

// Copy this file to config.php and set credentials for your local XAMPP MySQL.
return [
    'dsn' => 'mysql:host=127.0.0.1;dbname=agrimarket;charset=utf8mb4',
    'username' => 'root',
    'password' => '',
    'session_days' => 7,
    // Chapa TEST key only for coursework development. Keep this private.
    'chapa_secret_key' => '',
    // Optional HTTPS URLs. Leave blank for local Android-emulator demos.
    'chapa_callback_url' => '',
    'chapa_return_url' => '',
    // Put the Firebase service-account JSON outside C:\\xampp\\htdocs.
    'firebase_service_account_path' => '',
    'firebase_project_id' => 'agrimarket-ec401',
];
