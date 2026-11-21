<?php
declare(strict_types=1);

if (PHP_SAPI !== 'cli') {
    http_response_code(404);
    exit;
}

$config = require __DIR__ . '/../config.php';
$pdo = new PDO($config['dsn'], $config['username'], $config['password'], [
    PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
    PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
]);

fwrite(STDOUT, 'Admin email: ');
$email = strtolower(trim((string) fgets(STDIN)));
fwrite(STDOUT, 'Admin display name: ');
$name = trim((string) fgets(STDIN));
fwrite(STDOUT, 'Admin password (minimum 8 characters): ');
$password = trim((string) fgets(STDIN));
if (!filter_var($email, FILTER_VALIDATE_EMAIL) || $name === '' || strlen($name) > 50 || strlen($password) < 8) {
    fwrite(STDERR, "Invalid email, display name, or password.\n");
    exit(1);
}

$statement = $pdo->prepare(
    "INSERT INTO users (email, password_hash, display_name, role) VALUES (?, ?, ?, 'admin')"
);
$statement->execute([$email, password_hash($password, PASSWORD_DEFAULT), $name]);
fwrite(STDOUT, "Admin account created.\n");
