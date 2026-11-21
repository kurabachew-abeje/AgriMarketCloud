<?php
declare(strict_types=1);

header('Content-Type: application/json; charset=utf-8');
require_once __DIR__ . '/../src/Database.php';

final class ApiError extends RuntimeException
{
    public function __construct(public readonly int $status, string $message)
    {
        parent::__construct($message);
    }
}

function sendJson(bool $success, mixed $data = null, string $message = '', int $status = 200): never
{
    http_response_code($status);
    echo json_encode(
        ['success' => $success, 'data' => $data, 'message' => $message],
        JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES
    );
    exit;
}

function fail(int $status, string $message): never
{
    throw new ApiError($status, $message);
}

function requestBody(): array
{
    $contentType = strtolower((string)($_SERVER['CONTENT_TYPE'] ?? ''));
    if (str_starts_with($contentType, 'multipart/form-data')) {
        return is_array($_POST) ? $_POST : [];
    }
    $raw = file_get_contents('php://input');
    if ($raw === false || trim($raw) === '') return [];
    $body = json_decode($raw, true);
    if (!is_array($body)) fail(400, 'Request body must be a JSON object.');
    return $body;
}

function requiredString(array $body, string $key, int $maxLength, bool $allowEmpty = false): string
{
    $value = trim((string)($body[$key] ?? ''));
    if ((!$allowEmpty && $value === '') || mb_strlen($value) > $maxLength) {
        fail(422, ucfirst($key) . ' is required and must be at most ' . $maxLength . ' characters.');
    }
    return $value;
}

function userPayload(array $row): array
{
    return [
        'id' => (string)$row['id'],
        'email' => (string)$row['email'],
        'displayName' => (string)$row['display_name'],
        'role' => (string)$row['role'],
        'isActive' => (bool)$row['is_active'],
    ];
}

function createSession(PDO $pdo, array $user): array
{
    $config = require __DIR__ . '/../config.php';
    $token = bin2hex(random_bytes(32));
    $expiresAt = (new DateTimeImmutable('now'))
        ->modify('+' . max(1, (int)($config['session_days'] ?? 7)) . ' days')
        ->format('Y-m-d H:i:s');
    $statement = $pdo->prepare(
        'INSERT INTO user_sessions (user_id, token_hash, expires_at) VALUES (?, ?, ?)'
    );
    $statement->execute([(int)$user['id'], hash('sha256', $token), $expiresAt]);
    return ['token' => $token, 'user' => userPayload($user)];
}

function bearerToken(): string
{
    $headers = function_exists('getallheaders') ? getallheaders() : [];
    $authorization = '';
    foreach ($headers as $name => $value) {
        if (strcasecmp((string)$name, 'Authorization') === 0) $authorization = (string)$value;
    }
    if ($authorization === '') $authorization = (string)($_SERVER['HTTP_AUTHORIZATION'] ?? '');
    if (!preg_match('/^Bearer\s+([A-Fa-f0-9]{64})$/', trim($authorization), $matches)) {
        fail(401, 'A valid bearer token is required.');
    }
    return $matches[1];
}

function currentUser(PDO $pdo): array
{
    $token = bearerToken();
    $statement = $pdo->prepare(
        'SELECT s.id AS session_id, u.id, u.email, u.display_name, u.role, u.is_active '
        . 'FROM user_sessions s JOIN users u ON u.id = s.user_id '
        . 'WHERE s.token_hash = ? AND s.revoked_at IS NULL AND s.expires_at > NOW() LIMIT 1'
    );
    $statement->execute([hash('sha256', $token)]);
    $user = $statement->fetch();
    if (!$user || !(bool)$user['is_active']) fail(401, 'Your session is invalid or expired.');
    return $user;
}

function requireRole(array $user, array $roles): void
{
    if (!in_array((string)$user['role'], $roles, true)) fail(403, 'You do not have permission to perform this action.');
}

function productRow(PDO $pdo, int $id): ?array
{
    $statement = $pdo->prepare(
        'SELECT p.id, p.seller_id, s.display_name AS seller_name, p.category_id, c.name AS category, p.name, p.description, '
        . 'p.quantity, p.unit, p.price_etb, p.image_url, p.status '
        . 'FROM products p JOIN categories c ON c.id = p.category_id JOIN users s ON s.id = p.seller_id WHERE p.id = ? LIMIT 1'
    );
    $statement->execute([$id]);
    $row = $statement->fetch();
    return $row ?: null;
}

function productPayload(array $row): array
{
    return [
        'id' => (string)$row['id'],
        'name' => (string)$row['name'],
        'category' => (string)$row['category'],
        'categoryId' => (string)$row['category_id'],
        'description' => (string)$row['description'],
        'priceETB' => (float)$row['price_etb'],
        'quantity' => (float)$row['quantity'],
        'unit' => (string)$row['unit'],
        'imageUrl' => (string)$row['image_url'],
        'sellerId' => (string)$row['seller_id'],
        'sellerName' => (string)($row['seller_name'] ?? ''),
        'status' => (string)$row['status'],
    ];
}

function validateProduct(PDO $pdo, array $body): array
{
    $name = requiredString($body, 'name', 120);
    $description = requiredString($body, 'description', 4000, true);
    $unit = requiredString($body, 'unit', 30);
    $imageUrl = requiredString($body, 'imageUrl', 500, true);
    $categoryId = filter_var($body['categoryId'] ?? null, FILTER_VALIDATE_INT);
    $quantity = filter_var($body['quantity'] ?? null, FILTER_VALIDATE_FLOAT);
    $price = filter_var($body['priceETB'] ?? null, FILTER_VALIDATE_FLOAT);
    $status = (string)($body['status'] ?? 'draft');
    if (!$categoryId || $quantity === false || $quantity < 0 || $price === false || $price < 0) {
        fail(422, 'Choose a category and enter valid non-negative quantity and price.');
    }
    if (!in_array($status, ['draft', 'published', 'unavailable'], true)) fail(422, 'Invalid product status.');
    $category = $pdo->prepare('SELECT id FROM categories WHERE id = ?');
    $category->execute([$categoryId]);
    if (!$category->fetch()) fail(422, 'The selected category does not exist.');
    $scheme = strtolower((string)(parse_url($imageUrl, PHP_URL_SCHEME) ?: ''));
    $externalImage = filter_var($imageUrl, FILTER_VALIDATE_URL) && in_array($scheme, ['http', 'https'], true);
    $storedImage = preg_match('#^uploads/products/[a-f0-9]{32}\.(?:jpg|png|webp)$#i', $imageUrl) === 1;
    if ($imageUrl !== '' && !$externalImage && !$storedImage) {
        fail(422, 'Choose a valid image URL or upload a product photo.');
    }
    return [$name, $description, (int)$categoryId, (float)$quantity, $unit, (float)$price, $imageUrl, $status];
}

function storeProductImage(): ?array
{
    if (!isset($_FILES['image']) || !is_array($_FILES['image'])) return null;
    $file = $_FILES['image'];
    $error = (int)($file['error'] ?? UPLOAD_ERR_NO_FILE);
    if ($error === UPLOAD_ERR_NO_FILE) return null;
    if ($error === UPLOAD_ERR_INI_SIZE || $error === UPLOAD_ERR_FORM_SIZE) {
        fail(413, 'The photo is too large. Choose an image under 5 MB.');
    }
    if ($error !== UPLOAD_ERR_OK) fail(422, 'The photo could not be uploaded. Please choose it again.');
    if ((int)($file['size'] ?? 0) <= 0 || (int)$file['size'] > 5 * 1024 * 1024) {
        fail(413, 'Choose an image under 5 MB.');
    }

    $temporaryPath = (string)($file['tmp_name'] ?? '');
    if ($temporaryPath === '' || !is_uploaded_file($temporaryPath)) fail(400, 'The uploaded photo is invalid.');
    $mime = (new finfo(FILEINFO_MIME_TYPE))->file($temporaryPath);
    $extension = match ($mime) {
        'image/jpeg' => 'jpg',
        'image/png' => 'png',
        'image/webp' => 'webp',
        default => fail(415, 'Use a JPG, PNG, or WebP image.'),
    };

    $directory = __DIR__ . '/../uploads/products';
    if (!is_dir($directory) && !mkdir($directory, 0755, true) && !is_dir($directory)) {
        fail(500, 'The product photo folder could not be created.');
    }
    $filename = bin2hex(random_bytes(16)) . '.' . $extension;
    $destination = $directory . '/' . $filename;
    if (!move_uploaded_file($temporaryPath, $destination)) fail(500, 'The product photo could not be saved.');
    return ['url' => 'uploads/products/' . $filename, 'path' => $destination];
}

function deleteManagedProductImage(string $imageUrl): void
{
    if (!preg_match('#^uploads/products/([a-f0-9]{32}\.(?:jpg|png|webp))$#i', $imageUrl, $matches)) return;
    $path = __DIR__ . '/../uploads/products/' . $matches[1];
    if (is_file($path)) @unlink($path);
}

function orderPayload(PDO $pdo, array $order): array
{
    $items = $pdo->prepare(
        'SELECT oi.product_id, p.name, oi.quantity, oi.unit_price_etb '
        . 'FROM order_items oi JOIN products p ON p.id = oi.product_id WHERE oi.order_id = ? ORDER BY oi.id'
    );
    $items->execute([(int)$order['id']]);
    $rows = array_map(static fn(array $item): array => [
        'productId' => (string)$item['product_id'],
        'productName' => (string)$item['name'],
        'quantity' => (float)$item['quantity'],
        'priceETB' => (float)$item['unit_price_etb'],
    ], $items->fetchAll());
    $paymentQuery = $pdo->prepare(
        'SELECT p.id, p.status, p.checkout_url, r.status AS refund_status '
        . 'FROM payment_orders po JOIN payments p ON p.id = po.payment_id '
        . 'LEFT JOIN refunds r ON r.order_id = po.order_id WHERE po.order_id = ? LIMIT 1'
    );
    $paymentQuery->execute([(int)$order['id']]);
    $payment = $paymentQuery->fetch() ?: null;
    return [
        'id' => (string)$order['id'],
        'buyerId' => (string)$order['buyer_id'],
        'farmerId' => (string)$order['farmer_id'],
        'status' => (string)$order['status'],
        'totalETB' => (float)$order['total_etb'],
        'createdAt' => (string)$order['created_at'],
        'paymentId' => $payment ? (string)$payment['id'] : '',
        'paymentStatus' => $payment ? (string)$payment['status'] : 'legacy',
        'checkoutUrl' => $payment ? (string)($payment['checkout_url'] ?? '') : '',
        'refundStatus' => $payment ? (string)($payment['refund_status'] ?? '') : '',
        'items' => $rows,
    ];
}

require_once __DIR__ . '/../src/FeatureApi.php';

$pdo = null;
try {
    $pdo = databaseConnection();
    $method = strtoupper((string)($_SERVER['REQUEST_METHOD'] ?? 'GET'));
    $path = (string)(parse_url((string)($_SERVER['REQUEST_URI'] ?? '/'), PHP_URL_PATH) ?: '/');
    $route = (string)($_SERVER['PATH_INFO'] ?? '');
    if ($route === '') {
        $apiOffset = strpos($path, '/api/');
        if ($apiOffset !== false) $route = substr($path, $apiOffset + 4);
    }
    $route = '/' . trim($route, '/');
    if ($route === '//') $route = '/';
    $body = requestBody();
    if (
        $method === 'POST'
        && str_starts_with(strtolower((string)($_SERVER['CONTENT_TYPE'] ?? '')), 'multipart/form-data')
        && strtoupper((string)($body['_method'] ?? '')) === 'PUT'
    ) {
        $method = 'PUT';
    }

    if (handleFeatureRoute($pdo, $method, $route, $body)) return;

    if ($method === 'GET' && $route === '/health') {
        sendJson(true, ['service' => 'AgriMarket API', 'database' => 'connected'], 'OK');
    }

    if ($route === '/auth/register' && $method === 'POST') {
        $email = strtolower(requiredString($body, 'email', 190));
        $name = requiredString($body, 'displayName', 50);
        $password = (string)($body['password'] ?? '');
        $role = (string)($body['role'] ?? 'buyer');
        if (!filter_var($email, FILTER_VALIDATE_EMAIL)) fail(422, 'Enter a valid email address.');
        if (strlen($password) < 8) fail(422, 'Password must contain at least 8 characters.');
        if (!in_array($role, ['buyer', 'farmer'], true)) fail(422, 'New accounts can be Buyers or Farmers.');
        $exists = $pdo->prepare('SELECT id FROM users WHERE email = ? LIMIT 1');
        $exists->execute([$email]);
        if ($exists->fetch()) fail(409, 'An account with this email already exists.');
        $insert = $pdo->prepare('INSERT INTO users (email, password_hash, display_name, role) VALUES (?, ?, ?, ?)');
        $insert->execute([$email, password_hash($password, PASSWORD_DEFAULT), $name, $role]);
        $user = ['id' => (int)$pdo->lastInsertId(), 'email' => $email, 'display_name' => $name, 'role' => $role, 'is_active' => 1];
        sendJson(true, createSession($pdo, $user), 'Account created.', 201);
    }

    if ($route === '/auth/login' && $method === 'POST') {
        $email = strtolower(requiredString($body, 'email', 190));
        $password = (string)($body['password'] ?? '');
        $statement = $pdo->prepare('SELECT * FROM users WHERE email = ? LIMIT 1');
        $statement->execute([$email]);
        $user = $statement->fetch();
        if (!$user || !(bool)$user['is_active'] || !password_verify($password, (string)$user['password_hash'])) {
            fail(401, 'Email or password is incorrect.');
        }
        if (password_needs_rehash((string)$user['password_hash'], PASSWORD_DEFAULT)) {
            $rehash = $pdo->prepare('UPDATE users SET password_hash = ? WHERE id = ?');
            $rehash->execute([password_hash($password, PASSWORD_DEFAULT), (int)$user['id']]);
        }
        sendJson(true, createSession($pdo, $user), 'Signed in.');
    }

    if ($route === '/auth/logout' && $method === 'POST') {
        $user = currentUser($pdo);
        $statement = $pdo->prepare('UPDATE user_sessions SET revoked_at = NOW() WHERE id = ?');
        $statement->execute([(int)$user['session_id']]);
        sendJson(true, true, 'Signed out.');
    }

    if ($route === '/profile') {
        $user = currentUser($pdo);
        if ($method === 'GET') sendJson(true, userPayload($user));
        if ($method === 'PATCH') {
            $name = requiredString($body, 'displayName', 50);
            $statement = $pdo->prepare('UPDATE users SET display_name = ? WHERE id = ?');
            $statement->execute([$name, (int)$user['id']]);
            $user['display_name'] = $name;
            sendJson(true, userPayload($user), 'Profile updated.');
        }
    }

    if ($route === '/users' && $method === 'GET') {
        requireRole(currentUser($pdo), ['admin']);
        $rows = $pdo->query('SELECT id, email, display_name, role, is_active FROM users ORDER BY created_at DESC')->fetchAll();
        sendJson(true, array_map('userPayload', $rows));
    }
    if ($route === '/users' && $method === 'POST') {
        requireRole(currentUser($pdo), ['admin']);
        $email = strtolower(requiredString($body, 'email', 190));
        $name = requiredString($body, 'displayName', 50);
        $password = (string)($body['password'] ?? '');
        $role = (string)($body['role'] ?? 'buyer');
        if (!filter_var($email, FILTER_VALIDATE_EMAIL) || strlen($password) < 8 || !in_array($role, ['admin','farmer','buyer'], true)) {
            fail(422, 'Provide a valid email, a password of at least 8 characters, and a valid role.');
        }
        $statement = $pdo->prepare('INSERT INTO users (email, password_hash, display_name, role) VALUES (?, ?, ?, ?)');
        try { $statement->execute([$email, password_hash($password, PASSWORD_DEFAULT), $name, $role]); }
        catch (PDOException $exception) { if ($exception->getCode() === '23000') fail(409, 'That email is already in use.'); throw $exception; }
        $user = ['id' => (int)$pdo->lastInsertId(), 'email' => $email, 'display_name' => $name, 'role' => $role, 'is_active' => 1];
        sendJson(true, userPayload($user), 'User created.', 201);
    }
    if (preg_match('#^/users/(\d+)$#', $route, $matches) && $method === 'PATCH') {
        $actor = currentUser($pdo);
        requireRole($actor, ['admin']);
        $id = (int)$matches[1];
        $statement = $pdo->prepare('SELECT id, email, display_name, role, is_active FROM users WHERE id = ?');
        $statement->execute([$id]);
        $target = $statement->fetch();
        if (!$target) fail(404, 'User was not found.');
        if ($id === (int)$actor['id'] && array_key_exists('isActive', $body) && !(bool)$body['isActive']) {
            fail(422, 'You cannot deactivate your own account.');
        }
        $role = (string)($body['role'] ?? $target['role']);
        $active = array_key_exists('isActive', $body) ? (int)(bool)$body['isActive'] : (int)$target['is_active'];
        $name = array_key_exists('displayName', $body) ? requiredString($body, 'displayName', 50) : (string)$target['display_name'];
        if (!in_array($role, ['admin','farmer','buyer'], true)) fail(422, 'Invalid role.');
        if ($id === (int)$actor['id'] && $role !== 'admin') fail(422, 'You cannot remove your own administrator role.');
        $update = $pdo->prepare('UPDATE users SET role = ?, is_active = ?, display_name = ? WHERE id = ?');
        $update->execute([$role, $active, $name, $id]);
        $target['role'] = $role; $target['is_active'] = $active; $target['display_name'] = $name;
        sendJson(true, userPayload($target), 'User updated.');
    }

    if ($route === '/categories' && $method === 'GET') {
        $rows = $pdo->query('SELECT id, name, description FROM categories ORDER BY name')->fetchAll();
        $data = array_map(static fn(array $row): array => ['id' => (string)$row['id'], 'name' => $row['name'], 'description' => $row['description']], $rows);
        sendJson(true, $data);
    }
    if ($route === '/categories' && $method === 'POST') {
        requireRole(currentUser($pdo), ['admin']);
        $name = requiredString($body, 'name', 80);
        $description = requiredString($body, 'description', 255, true);
        $statement = $pdo->prepare('INSERT INTO categories (name, description) VALUES (?, ?)');
        try { $statement->execute([$name, $description]); }
        catch (PDOException $exception) { if ($exception->getCode() === '23000') fail(409, 'Category already exists.'); throw $exception; }
        sendJson(true, ['id' => (string)$pdo->lastInsertId(), 'name' => $name, 'description' => $description], 'Category created.', 201);
    }
    if (preg_match('#^/categories/(\d+)$#', $route, $matches)) {
        requireRole(currentUser($pdo), ['admin']);
        $id = (int)$matches[1];
        if ($method === 'PUT' || $method === 'PATCH') {
            $name = requiredString($body, 'name', 80);
            $description = requiredString($body, 'description', 255, true);
            $statement = $pdo->prepare('UPDATE categories SET name = ?, description = ? WHERE id = ?');
            try { $statement->execute([$name, $description, $id]); }
            catch (PDOException $exception) { if ($exception->getCode() === '23000') fail(409, 'Category name is already in use.'); throw $exception; }
            if ($statement->rowCount() === 0) {
                $check = $pdo->prepare('SELECT id FROM categories WHERE id = ?'); $check->execute([$id]);
                if (!$check->fetch()) fail(404, 'Category was not found.');
            }
            sendJson(true, ['id' => (string)$id, 'name' => $name, 'description' => $description], 'Category updated.');
        }
        if ($method === 'DELETE') {
            $statement = $pdo->prepare('DELETE FROM categories WHERE id = ?');
            try { $statement->execute([$id]); }
            catch (PDOException $exception) { if ($exception->getCode() === '23000') fail(409, 'Move or delete products in this category first.'); throw $exception; }
            if ($statement->rowCount() === 0) fail(404, 'Category was not found.');
            sendJson(true, true, 'Category deleted.');
        }
    }

    if ($route === '/products' && $method === 'GET') {
        $mine = in_array(strtolower((string)($_GET['mine'] ?? '')), ['1', 'true', 'yes'], true);
        $where = [];
        $params = [];
        if ($mine) {
            $actor = currentUser($pdo); requireRole($actor, ['farmer', 'admin']);
            if ($actor['role'] === 'farmer') { $where[] = 'p.seller_id = ?'; $params[] = (int)$actor['id']; }
        } else {
            $where[] = "p.status = 'published'";
            $where[] = 'p.quantity > 0';
            $where[] = "s.is_active = 1 AND s.role = 'farmer'";
        }
        $search = trim((string)($_GET['search'] ?? ''));
        if (mb_strlen($search) > 100) fail(422, 'Search text is too long.');
        if ($search !== '') { $where[] = '(p.name LIKE ? OR p.description LIKE ? OR c.name LIKE ?)'; $like = '%' . $search . '%'; array_push($params, $like, $like, $like); }
        $categoryId = (string)($_GET['categoryId'] ?? '');
        if ($categoryId !== '') { if (!ctype_digit($categoryId)) fail(422, 'Invalid category filter.'); $where[] = 'p.category_id = ?'; $params[] = (int)$categoryId; }
        $category = trim((string)($_GET['category'] ?? ''));
        if ($category !== '') { if (mb_strlen($category) > 80) fail(422, 'Category filter is too long.'); $where[] = 'c.name = ?'; $params[] = $category; }
        $sql = 'SELECT p.id, p.seller_id, s.display_name AS seller_name, p.category_id, c.name AS category, p.name, p.description, p.quantity, p.unit, p.price_etb, p.image_url, p.status FROM products p JOIN categories c ON c.id = p.category_id JOIN users s ON s.id = p.seller_id';
        if ($where) $sql .= ' WHERE ' . implode(' AND ', $where);
        $sql .= ' ORDER BY p.created_at DESC LIMIT 200';
        $statement = $pdo->prepare($sql); $statement->execute($params);
        sendJson(true, array_map('productPayload', $statement->fetchAll()));
    }
    if (preg_match('#^/products/(\d+)$#', $route, $matches) && $method === 'GET') {
        $row = productRow($pdo, (int)$matches[1]);
        if (!$row) fail(404, 'Product was not found.');
        if ($row['status'] !== 'published') {
            $actor = currentUser($pdo);
            if ((int)$row['seller_id'] !== (int)$actor['id'] && $actor['role'] !== 'admin') fail(404, 'Product was not found.');
        }
        $sellerStatement = $pdo->prepare('SELECT role, is_active FROM users WHERE id = ?');
        $sellerStatement->execute([(int)$row['seller_id']]);
        $seller = $sellerStatement->fetch();
        if ($row['status'] === 'published' && (!$seller || !(bool)$seller['is_active'] || $seller['role'] !== 'farmer')) {
            $actor = currentUser($pdo);
            if ((int)$row['seller_id'] !== (int)$actor['id'] && $actor['role'] !== 'admin') fail(404, 'Product was not found.');
        }
        sendJson(true, productPayload($row));
    }
    if ($route === '/products' && $method === 'POST') {
        $actor = currentUser($pdo); requireRole($actor, ['farmer']);
        [$name, $description, $categoryId, $quantity, $unit, $price, $imageUrl, $status] = validateProduct($pdo, $body);
        $uploadedImage = storeProductImage();
        if ($uploadedImage !== null) $imageUrl = $uploadedImage['url'];
        $statement = $pdo->prepare('INSERT INTO products (seller_id, category_id, name, description, quantity, unit, price_etb, image_url, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)');
        try {
            $statement->execute([(int)$actor['id'], $categoryId, $name, $description, $quantity, $unit, $price, $imageUrl, $status]);
        } catch (Throwable $exception) {
            if ($uploadedImage !== null && is_file($uploadedImage['path'])) @unlink($uploadedImage['path']);
            throw $exception;
        }
        sendJson(true, productPayload(productRow($pdo, (int)$pdo->lastInsertId())), 'Product created.', 201);
    }
    if (preg_match('#^/products/(\d+)$#', $route, $matches) && in_array($method, ['PUT', 'PATCH', 'DELETE'], true)) {
        $actor = currentUser($pdo); requireRole($actor, ['farmer', 'admin']);
        $id = (int)$matches[1]; $row = productRow($pdo, $id);
        if (!$row) fail(404, 'Product was not found.');
        if ($actor['role'] !== 'admin' && (int)$row['seller_id'] !== (int)$actor['id']) fail(403, 'Farmers can manage only their own listings.');
        if ($method === 'DELETE') {
            $statement = $pdo->prepare('DELETE FROM products WHERE id = ?');
            try { $statement->execute([$id]); }
            catch (PDOException $exception) { if ($exception->getCode() === '23000') fail(409, 'Products with order or message history cannot be deleted.'); throw $exception; }
            deleteManagedProductImage((string)$row['image_url']);
            sendJson(true, true, 'Product deleted.');
        }
        [$name, $description, $categoryId, $quantity, $unit, $price, $imageUrl, $status] = validateProduct($pdo, $body);
        $oldImageUrl = (string)$row['image_url'];
        $uploadedImage = storeProductImage();
        if ($uploadedImage !== null) $imageUrl = $uploadedImage['url'];
        $statement = $pdo->prepare('UPDATE products SET category_id = ?, name = ?, description = ?, quantity = ?, unit = ?, price_etb = ?, image_url = ?, status = ? WHERE id = ?');
        try {
            $statement->execute([$categoryId, $name, $description, $quantity, $unit, $price, $imageUrl, $status, $id]);
        } catch (Throwable $exception) {
            if ($uploadedImage !== null && is_file($uploadedImage['path'])) @unlink($uploadedImage['path']);
            throw $exception;
        }
        if ($uploadedImage !== null || $imageUrl !== $oldImageUrl) deleteManagedProductImage($oldImageUrl);
        sendJson(true, productPayload(productRow($pdo, $id)), 'Product updated.');
    }

    if ($route === '/orders' && $method === 'GET') {
        $actor = currentUser($pdo); requireRole($actor, ['buyer','farmer','admin']);
        $sql = 'SELECT DISTINCT o.id, o.buyer_id, o.farmer_id, o.status, o.total_etb, o.created_at FROM orders o '
            . 'LEFT JOIN payment_orders po ON po.order_id = o.id LEFT JOIN payments pay ON pay.id = po.payment_id'; $params = [];
        if ($actor['role'] === 'buyer') { $sql .= ' WHERE o.buyer_id = ?'; $params[] = (int)$actor['id']; }
        if ($actor['role'] === 'farmer') { $sql .= ' WHERE o.farmer_id = ? AND (po.payment_id IS NULL OR pay.status = \'success\')'; $params[] = (int)$actor['id']; }
        $sql .= ' ORDER BY o.created_at DESC LIMIT 200';
        $statement = $pdo->prepare($sql); $statement->execute($params);
        sendJson(true, array_map(static fn(array $order): array => orderPayload($pdo, $order), $statement->fetchAll()));
    }
    if ($route === '/orders' && $method === 'POST') {
        $buyer = currentUser($pdo); requireRole($buyer, ['buyer']);
        $items = $body['items'] ?? null;
        if (!is_array($items) || count($items) < 1 || count($items) > 50) fail(422, 'An order must contain between 1 and 50 products.');
        $combined = [];
        foreach ($items as $item) {
            $productId = filter_var($item['productId'] ?? null, FILTER_VALIDATE_INT);
            $quantity = filter_var($item['quantity'] ?? null, FILTER_VALIDATE_FLOAT);
            if (!$productId || $quantity === false || $quantity <= 0) fail(422, 'Each order item needs a product and positive quantity.');
            $combined[$productId] = ($combined[$productId] ?? 0) + $quantity;
        }
        $pdo->beginTransaction();
        try {
            $groups = [];
            foreach ($combined as $productId => $quantity) {
                $statement = $pdo->prepare('SELECT p.id, p.seller_id, p.name, p.quantity, p.price_etb, p.status, u.is_active, u.role FROM products p JOIN users u ON u.id = p.seller_id WHERE p.id = ? FOR UPDATE');
                $statement->execute([(int)$productId]); $product = $statement->fetch();
                if (!$product || $product['status'] !== 'published' || !(bool)$product['is_active'] || $product['role'] !== 'farmer') fail(422, 'A selected product is no longer available.');
                if ((float)$product['quantity'] < $quantity) fail(422, 'Requested quantity exceeds available stock for ' . $product['name'] . '.');
                $sellerId = (int)$product['seller_id'];
                $groups[$sellerId][] = ['product' => $product, 'quantity' => (float)$quantity];
            }
            $orderIds = [];
            foreach ($groups as $farmerId => $sellerItems) {
                $total = 0.0;
                foreach ($sellerItems as $entry) $total += (float)$entry['product']['price_etb'] * $entry['quantity'];
                $insertOrder = $pdo->prepare("INSERT INTO orders (buyer_id, farmer_id, status, total_etb) VALUES (?, ?, 'pending', ?)");
                $insertOrder->execute([(int)$buyer['id'], $farmerId, $total]); $orderId = (int)$pdo->lastInsertId();
                $insertItem = $pdo->prepare('INSERT INTO order_items (order_id, product_id, quantity, unit_price_etb) VALUES (?, ?, ?, ?)');
                $reserve = $pdo->prepare('UPDATE products SET quantity = quantity - ? WHERE id = ?');
                foreach ($sellerItems as $entry) {
                    $product = $entry['product']; $quantity = $entry['quantity'];
                    $insertItem->execute([$orderId, (int)$product['id'], $quantity, (float)$product['price_etb']]);
                    $reserve->execute([$quantity, (int)$product['id']]);
                }
                $orderIds[] = $orderId;
            }
            $pdo->commit();
        } catch (Throwable $exception) {
            if ($pdo->inTransaction()) $pdo->rollBack();
            throw $exception;
        }
        $results = [];
        foreach ($orderIds as $orderId) {
            $statement = $pdo->prepare('SELECT id, buyer_id, farmer_id, status, total_etb, created_at FROM orders WHERE id = ?');
            $statement->execute([$orderId]); $results[] = orderPayload($pdo, $statement->fetch());
        }
        sendJson(true, $results, 'Order placed.', 201);
    }
    if (preg_match('#^/orders/(\d+)$#', $route, $matches) && $method === 'PATCH') {
        $farmer = currentUser($pdo); requireRole($farmer, ['farmer']);
        $id = (int)$matches[1]; $newStatus = (string)($body['status'] ?? '');
        if (!in_array($newStatus, ['accepted','rejected','completed'], true)) fail(422, 'Choose accepted, rejected, or completed.');
        $pdo->beginTransaction();
        try {
            $statement = $pdo->prepare('SELECT id, farmer_id, status FROM orders WHERE id = ? FOR UPDATE');
            $statement->execute([$id]); $order = $statement->fetch();
            if (!$order || (int)$order['farmer_id'] !== (int)$farmer['id']) fail(404, 'Order was not found.');
            $valid = ($order['status'] === 'pending' && in_array($newStatus, ['accepted','rejected'], true))
                || ($order['status'] === 'accepted' && $newStatus === 'completed');
            if (!$valid) fail(409, 'That order status change is not allowed.');
            if ($newStatus === 'rejected') {
                $restore = $pdo->prepare('UPDATE products p JOIN order_items oi ON oi.product_id = p.id SET p.quantity = p.quantity + oi.quantity WHERE oi.order_id = ?');
                $restore->execute([$id]);
            }
            $update = $pdo->prepare('UPDATE orders SET status = ? WHERE id = ?'); $update->execute([$newStatus, $id]);
            $pdo->commit();
        } catch (Throwable $exception) {
            if ($pdo->inTransaction()) $pdo->rollBack();
            throw $exception;
        }
        $statement = $pdo->prepare('SELECT id, buyer_id, farmer_id, status, total_etb, created_at FROM orders WHERE id = ?');
        $statement->execute([$id]); sendJson(true, orderPayload($pdo, $statement->fetch()), 'Order updated.');
    }

    if ($route === '/advisory' && $method === 'GET') {
        $search = trim((string)($_GET['search'] ?? '')); $category = trim((string)($_GET['category'] ?? ''));
        if (mb_strlen($search) > 100 || mb_strlen($category) > 80) fail(422, 'Search filter is too long.');
        $where = ['is_published = 1']; $params = [];
        if ($search !== '') { $where[] = '(title LIKE ? OR body LIKE ?)'; $like = '%' . $search . '%'; $params[] = $like; $params[] = $like; }
        if ($category !== '') { $where[] = 'category = ?'; $params[] = $category; }
        $statement = $pdo->prepare('SELECT id, title, body, category, created_at FROM advisory_articles WHERE ' . implode(' AND ', $where) . ' ORDER BY created_at DESC LIMIT 200');
        $statement->execute($params); $rows = $statement->fetchAll();
        $data = array_map(static fn(array $row): array => [
            'id' => (string)$row['id'], 'title' => $row['title'], 'body' => $row['body'],
            'category' => $row['category'], 'date' => (string)$row['created_at'],
        ], $rows);
        sendJson(true, $data);
    }
    if ($route === '/advisory' && $method === 'POST') {
        $author = currentUser($pdo); requireRole($author, ['admin']);
        $title = requiredString($body, 'title', 160); $content = requiredString($body, 'body', 10000);
        $category = requiredString($body, 'category', 80); $published = (int)(bool)($body['isPublished'] ?? true);
        $statement = $pdo->prepare('INSERT INTO advisory_articles (author_id, title, body, category, is_published) VALUES (?, ?, ?, ?, ?)');
        $statement->execute([(int)$author['id'], $title, $content, $category, $published]);
        sendJson(true, ['id' => (string)$pdo->lastInsertId(), 'title' => $title, 'body' => $content, 'category' => $category, 'isPublished' => (bool)$published], 'Article created.', 201);
    }
    if (preg_match('#^/advisory/(\d+)$#', $route, $matches) && in_array($method, ['PUT','PATCH','DELETE'], true)) {
        $author = currentUser($pdo); requireRole($author, ['admin']); $id = (int)$matches[1];
        if ($method === 'DELETE') {
            $statement = $pdo->prepare('DELETE FROM advisory_articles WHERE id = ?'); $statement->execute([$id]);
            if ($statement->rowCount() === 0) fail(404, 'Article was not found.');
            sendJson(true, true, 'Article deleted.');
        }
        $title = requiredString($body, 'title', 160); $content = requiredString($body, 'body', 10000);
        $category = requiredString($body, 'category', 80); $published = (int)(bool)($body['isPublished'] ?? true);
        $statement = $pdo->prepare('UPDATE advisory_articles SET title = ?, body = ?, category = ?, is_published = ? WHERE id = ?');
        $statement->execute([$title, $content, $category, $published, $id]);
        if ($statement->rowCount() === 0) { $check = $pdo->prepare('SELECT id FROM advisory_articles WHERE id = ?'); $check->execute([$id]); if (!$check->fetch()) fail(404, 'Article was not found.'); }
        sendJson(true, ['id' => (string)$id, 'title' => $title, 'body' => $content, 'category' => $category, 'isPublished' => (bool)$published], 'Article updated.');
    }

    if ($route === '/dashboard' && $method === 'GET') {
        requireRole(currentUser($pdo), ['admin']);
        $summary = [
            'totalUsers' => (int)$pdo->query('SELECT COUNT(*) FROM users')->fetchColumn(),
            'totalProducts' => (int)$pdo->query("SELECT COUNT(*) FROM products WHERE status = 'published'")->fetchColumn(),
            'totalOrders' => (int)$pdo->query('SELECT COUNT(*) FROM orders')->fetchColumn(),
            'pendingOrders' => (int)$pdo->query("SELECT COUNT(*) FROM orders WHERE status = 'pending'")->fetchColumn(),
        ];
        $perCategory = $pdo->query('SELECT c.name AS category, COUNT(p.id) AS productCount FROM categories c LEFT JOIN products p ON p.category_id = c.id GROUP BY c.id, c.name ORDER BY c.name')->fetchAll();
        $ordersPerCategory = $pdo->query('SELECT c.name AS category, COUNT(DISTINCT o.id) AS orderCount FROM categories c LEFT JOIN products p ON p.category_id = c.id LEFT JOIN order_items oi ON oi.product_id = p.id LEFT JOIN orders o ON o.id = oi.order_id GROUP BY c.id, c.name ORDER BY c.name')->fetchAll();
        $top = $pdo->query('SELECT p.id AS productId, p.name AS productName, COALESCE(SUM(CASE WHEN o.status IN (\'accepted\',\'completed\') THEN oi.quantity ELSE 0 END),0) AS unitsOrdered FROM products p LEFT JOIN order_items oi ON oi.product_id = p.id LEFT JOIN orders o ON o.id = oi.order_id GROUP BY p.id, p.name ORDER BY unitsOrdered DESC LIMIT 5')->fetchAll();
        $summary['productsByCategory'] = array_map(static fn(array $row): array => ['category' => $row['category'], 'count' => (int)$row['productCount']], $perCategory);
        $summary['ordersByCategory'] = array_map(static fn(array $row): array => ['category' => $row['category'], 'count' => (int)$row['orderCount']], $ordersPerCategory);
        $summary['topProducts'] = array_map(static fn(array $row): array => ['productId' => (string)$row['productId'], 'productName' => $row['productName'], 'quantity' => (float)$row['unitsOrdered']], $top);
        sendJson(true, $summary);
    }

    sendJson(false, null, 'Endpoint was not found.', 404);
} catch (ApiError $error) {
    sendJson(false, null, $error->getMessage(), $error->status);
} catch (Throwable $error) {
    error_log('AgriMarket API error: ' . $error->getMessage());
    sendJson(false, null, 'A server error occurred. Check the PHP error log.', 500);
}
