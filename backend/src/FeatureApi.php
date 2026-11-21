<?php
declare(strict_types=1);

/** Optional integrations for checkout, messaging and device notifications. */

function featureConfig(): array
{
    static $config = null;
    if ($config === null) $config = require __DIR__ . '/../config.php';
    return $config;
}

function featureChapaRequest(string $method, string $path, ?array $payload = null, string $idempotencyKey = ''): array
{
    $key = trim((string)(featureConfig()['chapa_secret_key'] ?? ''));
    if ($key === '') fail(503, 'Online checkout is not configured yet. Add a Chapa test key to the private backend config.');
    if (!function_exists('curl_init')) fail(503, 'PHP cURL is required for the payment provider connection.');
    $headers = ['Authorization: Bearer ' . $key, 'Accept: application/json'];
    if ($payload !== null) $headers[] = 'Content-Type: application/json';
    if ($idempotencyKey !== '') $headers[] = 'Idempotency-Key: ' . $idempotencyKey;
    $handle = curl_init('https://api.chapa.global/v2' . $path);
    curl_setopt_array($handle, [
        CURLOPT_RETURNTRANSFER => true,
        CURLOPT_CUSTOMREQUEST => strtoupper($method),
        CURLOPT_HTTPHEADER => $headers,
        CURLOPT_CONNECTTIMEOUT => 8,
        CURLOPT_TIMEOUT => 25,
        CURLOPT_SSL_VERIFYPEER => true,
        CURLOPT_SSL_VERIFYHOST => 2,
    ]);
    if ($payload !== null) curl_setopt($handle, CURLOPT_POSTFIELDS, json_encode($payload, JSON_UNESCAPED_SLASHES));
    $raw = curl_exec($handle);
    $httpCode = (int)curl_getinfo($handle, CURLINFO_HTTP_CODE);
    $curlError = curl_error($handle);
    curl_close($handle);
    if (!is_string($raw)) return ['httpCode' => 0, 'data' => [], 'networkError' => $curlError ?: 'Provider connection failed.'];
    $decoded = json_decode($raw, true);
    return ['httpCode' => $httpCode, 'data' => is_array($decoded) ? $decoded : [], 'networkError' => ''];
}

function featureB64Url(string $value): string
{
    return rtrim(strtr(base64_encode($value), '+/', '-_'), '=');
}

function featureFcmAccessToken(array $serviceAccount): ?string
{
    static $cachedToken = null;
    static $cachedUntil = 0;
    if ($cachedToken !== null && time() < $cachedUntil - 60) return $cachedToken;
    if (!function_exists('openssl_sign') || !function_exists('curl_init')) return null;
    $now = time();
    $header = featureB64Url(json_encode(['alg' => 'RS256', 'typ' => 'JWT']));
    $claims = featureB64Url(json_encode([
        'iss' => $serviceAccount['client_email'] ?? '',
        'scope' => 'https://www.googleapis.com/auth/firebase.messaging',
        'aud' => 'https://oauth2.googleapis.com/token',
        'iat' => $now,
        'exp' => $now + 3600,
    ]));
    $unsigned = $header . '.' . $claims;
    $signature = '';
    if (!openssl_sign($unsigned, $signature, (string)($serviceAccount['private_key'] ?? ''), OPENSSL_ALGO_SHA256)) return null;
    $jwt = $unsigned . '.' . featureB64Url($signature);
    $handle = curl_init('https://oauth2.googleapis.com/token');
    curl_setopt_array($handle, [
        CURLOPT_RETURNTRANSFER => true,
        CURLOPT_POST => true,
        CURLOPT_POSTFIELDS => http_build_query([
            'grant_type' => 'urn:ietf:params:oauth:grant-type:jwt-bearer',
            'assertion' => $jwt,
        ]),
        CURLOPT_HTTPHEADER => ['Content-Type: application/x-www-form-urlencoded'],
        CURLOPT_CONNECTTIMEOUT => 4,
        CURLOPT_TIMEOUT => 8,
        CURLOPT_SSL_VERIFYPEER => true,
        CURLOPT_SSL_VERIFYHOST => 2,
    ]);
    $raw = curl_exec($handle);
    curl_close($handle);
    $result = is_string($raw) ? json_decode($raw, true) : null;
    if (!is_array($result) || empty($result['access_token'])) return null;
    $cachedToken = (string)$result['access_token'];
    $cachedUntil = $now + (int)($result['expires_in'] ?? 3600);
    return $cachedToken;
}

function featureSendPush(PDO $pdo, int $userId, string $title, string $body, string $type, string $referenceId): void
{
    try {
        $insert = $pdo->prepare('INSERT INTO notifications (user_id, title, body, notification_type, reference_id) VALUES (?, ?, ?, ?, ?)');
        $insert->execute([$userId, mb_substr($title, 0, 120), mb_substr($body, 0, 500), $type, mb_substr($referenceId, 0, 80)]);
    } catch (Throwable $exception) {
        error_log('AgriMarket notification record failed: ' . $exception->getMessage());
        return;
    }

    // History is saved even when Firebase has not yet been configured.
    $config = featureConfig();
    $credentialPath = trim((string)($config['firebase_service_account_path'] ?? ''));
    if ($credentialPath === '' || !is_file($credentialPath)) return;
    $serviceAccount = json_decode((string)file_get_contents($credentialPath), true);
    if (!is_array($serviceAccount)) return;
    $projectId = trim((string)($config['firebase_project_id'] ?? $serviceAccount['project_id'] ?? ''));
    $accessToken = featureFcmAccessToken($serviceAccount);
    if ($projectId === '' || $accessToken === null || !function_exists('curl_init')) return;

    $tokens = $pdo->prepare('SELECT id, token FROM fcm_tokens WHERE user_id = ?');
    $tokens->execute([$userId]);
    foreach ($tokens->fetchAll() as $device) {
        $handle = curl_init('https://fcm.googleapis.com/v1/projects/' . rawurlencode($projectId) . '/messages:send');
        $message = ['message' => [
            'token' => (string)$device['token'],
            'notification' => ['title' => $title, 'body' => $body],
            'data' => ['type' => $type, 'referenceId' => $referenceId],
            'android' => ['priority' => 'HIGH'],
        ]];
        curl_setopt_array($handle, [
            CURLOPT_RETURNTRANSFER => true,
            CURLOPT_POST => true,
            CURLOPT_POSTFIELDS => json_encode($message, JSON_UNESCAPED_SLASHES),
            CURLOPT_HTTPHEADER => ['Authorization: Bearer ' . $accessToken, 'Content-Type: application/json'],
            CURLOPT_CONNECTTIMEOUT => 3,
            CURLOPT_TIMEOUT => 5,
            CURLOPT_SSL_VERIFYPEER => true,
            CURLOPT_SSL_VERIFYHOST => 2,
        ]);
        $raw = curl_exec($handle);
        $status = (int)curl_getinfo($handle, CURLINFO_HTTP_CODE);
        curl_close($handle);
        if ($status >= 400 && is_string($raw) && str_contains($raw, 'UNREGISTERED')) {
            $delete = $pdo->prepare('DELETE FROM fcm_tokens WHERE id = ?');
            $delete->execute([(int)$device['id']]);
        }
        if ($status >= 400) error_log('AgriMarket FCM send failed with HTTP ' . $status . '.');
    }
}

function featurePaymentPayload(array $payment): array
{
    return [
        'paymentId' => (string)$payment['id'],
        'status' => (string)$payment['status'],
        'amountETB' => ((int)$payment['amount_minor']) / 100,
        'currency' => (string)$payment['currency'],
        'checkoutUrl' => (string)($payment['checkout_url'] ?? ''),
        'merchantReference' => (string)$payment['merchant_reference'],
    ];
}

function featureFailPayment(PDO $pdo, int $paymentId, string $status): void
{
    $allowed = ['failed', 'cancelled', 'incomplete'];
    if (!in_array($status, $allowed, true)) $status = 'failed';
    $pdo->beginTransaction();
    try {
        $lock = $pdo->prepare('SELECT status FROM payments WHERE id = ? FOR UPDATE');
        $lock->execute([$paymentId]);
        $current = $lock->fetch();
        if (!$current || !in_array($current['status'], ['initializing', 'pending'], true)) { $pdo->commit(); return; }
        $restore = $pdo->prepare('UPDATE products p JOIN order_items oi ON oi.product_id = p.id JOIN payment_orders po ON po.order_id = oi.order_id SET p.quantity = p.quantity + oi.quantity WHERE po.payment_id = ?');
        $restore->execute([$paymentId]);
        $orders = $pdo->prepare("UPDATE orders o JOIN payment_orders po ON po.order_id = o.id SET o.status = 'rejected' WHERE po.payment_id = ? AND o.status = 'pending'");
        $orders->execute([$paymentId]);
        $update = $pdo->prepare('UPDATE payments SET status = ? WHERE id = ?');
        $update->execute([$status, $paymentId]);
        $buyer = $pdo->prepare('SELECT buyer_id FROM payments WHERE id = ?'); $buyer->execute([$paymentId]);
        $buyerId = (int)$buyer->fetchColumn();
        $pdo->commit();
        if ($buyerId > 0) featureSendPush($pdo, $buyerId, 'Payment not completed', 'Your checkout was not completed. The reserved items have been returned to stock.', 'payment', (string)$paymentId);
    } catch (Throwable $exception) {
        if ($pdo->inTransaction()) $pdo->rollBack();
        throw $exception;
    }
}

function featureExpirePendingPayments(PDO $pdo): void
{
    $expired = $pdo->query("SELECT id FROM payments WHERE status = 'pending' AND checkout_expires_at IS NOT NULL AND checkout_expires_at <= NOW() ORDER BY checkout_expires_at LIMIT 50")->fetchAll(PDO::FETCH_COLUMN);
    foreach ($expired as $paymentId) featureFailPayment($pdo, (int)$paymentId, 'incomplete');
}

function featureFinalizePayment(PDO $pdo, int $paymentId, string $status): void
{
    if ($status !== 'success') {
        featureFailPayment($pdo, $paymentId, $status);
        return;
    }
    $pdo->beginTransaction();
    try {
        $statement = $pdo->prepare('SELECT buyer_id, status FROM payments WHERE id = ? FOR UPDATE');
        $statement->execute([$paymentId]);
        $payment = $statement->fetch();
        if (!$payment) fail(404, 'Payment was not found.');
        if ($payment['status'] !== 'success') {
            $update = $pdo->prepare("UPDATE payments SET status = 'success' WHERE id = ?");
            $update->execute([$paymentId]);
        }
        $farmers = $pdo->prepare('SELECT DISTINCT o.farmer_id FROM orders o JOIN payment_orders po ON po.order_id = o.id WHERE po.payment_id = ?');
        $farmers->execute([$paymentId]);
        $farmerIds = array_map('intval', $farmers->fetchAll(PDO::FETCH_COLUMN));
        $buyerId = (int)$payment['buyer_id'];
        $pdo->commit();
        if ($payment['status'] !== 'success') {
            featureSendPush($pdo, $buyerId, 'Payment confirmed', 'Your AgriMarket payment was verified. Farmers can now process your order.', 'payment', (string)$paymentId);
            foreach ($farmerIds as $farmerId) featureSendPush($pdo, $farmerId, 'New paid order', 'A buyer has paid for an order. Open Orders to review it.', 'order', (string)$paymentId);
        }
    } catch (Throwable $exception) {
        if ($pdo->inTransaction()) $pdo->rollBack();
        throw $exception;
    }
}

function featureCreateCheckout(PDO $pdo, array $buyer, array $body): never
{
    $items = $body['items'] ?? null;
    if (!is_array($items) || count($items) < 1 || count($items) > 50) fail(422, 'A checkout must contain between 1 and 50 products.');
    $requestKey = requiredString($body, 'requestId', 64);
    if (!preg_match('/^[A-Za-z0-9._-]{8,64}$/', $requestKey)) fail(422, 'Checkout requestId must contain 8 to 64 letters, numbers, dots, underscores, or hyphens.');
    $combined = [];
    foreach ($items as $item) {
        if (!is_array($item)) fail(422, 'Each checkout item must be an object.');
        $productId = filter_var($item['productId'] ?? null, FILTER_VALIDATE_INT);
        $quantity = filter_var($item['quantity'] ?? null, FILTER_VALIDATE_FLOAT);
        if (!$productId || $quantity === false || !is_finite((float)$quantity) || $quantity <= 0 || round((float)$quantity, 2) !== (float)$quantity) {
            fail(422, 'Each checkout item needs a product and a quantity with at most two decimal places.');
        }
        $combined[$productId] = round(($combined[$productId] ?? 0.0) + (float)$quantity, 2);
    }
    ksort($combined);
    $requestHash = hash('sha256', json_encode($combined, JSON_PRESERVE_ZERO_FRACTION));
    $config = featureConfig();
    if (trim((string)($config['chapa_secret_key'] ?? '')) === '') fail(503, 'Online checkout is not configured yet. Add a Chapa test key to the private backend config.');

    $find = $pdo->prepare('SELECT * FROM payments WHERE buyer_id = ? AND request_key = ? LIMIT 1');
    $find->execute([(int)$buyer['id'], $requestKey]);
    $payment = $find->fetch();
    if ($payment) {
        if (!hash_equals((string)$payment['request_hash'], $requestHash)) fail(409, 'This checkout request was already used for a different cart.');
        if ($payment['status'] === 'success') sendJson(true, featurePaymentPayload($payment), 'Payment already verified.');
        if (in_array($payment['status'], ['failed', 'cancelled', 'incomplete'], true)) fail(409, 'This checkout attempt has ended. Start a new checkout.');
        if ($payment['checkout_url'] !== null && $payment['checkout_url'] !== '') sendJson(true, featurePaymentPayload($payment), 'Continue your secure checkout.');
        $paymentId = (int)$payment['id'];
    } else {
        $pdo->beginTransaction();
        try {
            $groups = [];
            $totalMinor = 0;
            foreach ($combined as $productId => $quantity) {
                $statement = $pdo->prepare('SELECT p.id, p.seller_id, p.name, p.quantity, p.price_etb, p.status, u.is_active, u.role FROM products p JOIN users u ON u.id = p.seller_id WHERE p.id = ? FOR UPDATE');
                $statement->execute([(int)$productId]); $product = $statement->fetch();
                if (!$product || $product['status'] !== 'published' || !(bool)$product['is_active'] || $product['role'] !== 'farmer') fail(422, 'A selected product is no longer available.');
                if ((int)$product['seller_id'] === (int)$buyer['id']) fail(422, 'You cannot purchase your own product.');
                if ((float)$product['quantity'] < $quantity) fail(422, 'Requested quantity exceeds available stock for ' . $product['name'] . '.');
                $groups[(int)$product['seller_id']][] = ['product' => $product, 'quantity' => $quantity];
            }
            foreach ($groups as $sellerItems) {
                $sellerTotal = 0.0;
                foreach ($sellerItems as $entry) $sellerTotal += (float)$entry['product']['price_etb'] * (float)$entry['quantity'];
                $sellerMinor = (int)round($sellerTotal * 100);
                if ($sellerMinor < 100) fail(422, 'Each farmer order must total at least 1.00 ETB so it can be refunded if rejected.');
                $totalMinor += $sellerMinor;
            }
            if ($totalMinor < 100) fail(422, 'The minimum Chapa checkout is 1.00 ETB.');
            $merchantReference = 'AG' . substr(hash('sha256', (string)$buyer['id'] . ':' . $requestKey), 0, 18);
            $insertPayment = $pdo->prepare("INSERT INTO payments (buyer_id, request_key, request_hash, amount_minor, currency, status, merchant_reference) VALUES (?, ?, ?, ?, 'ETB', 'initializing', ?)");
            $insertPayment->execute([(int)$buyer['id'], $requestKey, $requestHash, $totalMinor, $merchantReference]);
            $paymentId = (int)$pdo->lastInsertId();
            foreach ($groups as $farmerId => $sellerItems) {
                $total = 0.0;
                foreach ($sellerItems as $entry) $total += (float)$entry['product']['price_etb'] * $entry['quantity'];
                $insertOrder = $pdo->prepare("INSERT INTO orders (buyer_id, farmer_id, status, total_etb) VALUES (?, ?, 'pending', ?)");
                $insertOrder->execute([(int)$buyer['id'], $farmerId, $total]); $orderId = (int)$pdo->lastInsertId();
                $link = $pdo->prepare('INSERT INTO payment_orders (payment_id, order_id) VALUES (?, ?)'); $link->execute([$paymentId, $orderId]);
                $insertItem = $pdo->prepare('INSERT INTO order_items (order_id, product_id, quantity, unit_price_etb) VALUES (?, ?, ?, ?)');
                $reserve = $pdo->prepare('UPDATE products SET quantity = quantity - ? WHERE id = ?');
                foreach ($sellerItems as $entry) {
                    $product = $entry['product']; $quantity = $entry['quantity'];
                    $insertItem->execute([$orderId, (int)$product['id'], $quantity, (float)$product['price_etb']]);
                    $reserve->execute([$quantity, (int)$product['id']]);
                }
            }
            $pdo->commit();
        } catch (Throwable $exception) {
            if ($pdo->inTransaction()) $pdo->rollBack();
            throw $exception;
        }
        $paymentQuery = $pdo->prepare('SELECT * FROM payments WHERE id = ?'); $paymentQuery->execute([$paymentId]); $payment = $paymentQuery->fetch();
    }

    $idempotencyKey = 'agri-' . hash('sha256', (string)$buyer['id'] . ':' . $requestKey);
    $payload = [
        'amount' => (int)$payment['amount_minor'],
        'currency' => 'ETB',
        'merchant_reference' => (string)$payment['merchant_reference'],
        'customer' => [
            'email' => (string)$buyer['email'],
            'first_name' => explode(' ', trim((string)$buyer['display_name']), 2)[0],
            'last_name' => explode(' ', trim((string)$buyer['display_name']), 2)[1] ?? '',
        ],
    ];
    foreach (['chapa_callback_url' => 'callback_url', 'chapa_return_url' => 'return_url'] as $configKey => $providerKey) {
        $url = trim((string)($config[$configKey] ?? ''));
        if ($url !== '') $payload[$providerKey] = $url;
    }
    $result = featureChapaRequest('POST', '/payments/hosted', $payload, $idempotencyKey);
    if ($result['httpCode'] === 0) fail(503, 'The payment provider did not respond. Tap Try again to resume the same checkout safely.');
    $data = $result['data']['data'] ?? [];
    $checkoutUrl = is_array($data) ? trim((string)($data['checkout_url'] ?? '')) : '';
    if ($result['httpCode'] < 200 || $result['httpCode'] >= 300 || $checkoutUrl === '') {
        featureFailPayment($pdo, $paymentId, 'failed');
        fail(502, 'Chapa could not start checkout. Check the private key and try again.');
    }
    $providerReference = basename((string)(parse_url($checkoutUrl, PHP_URL_PATH) ?: ''));
    $expiresAt = isset($data['expires_at']) ? strtotime((string)$data['expires_at']) : false;
    $expiresAtSql = $expiresAt === false ? date('Y-m-d H:i:s', time() + 86400) : date('Y-m-d H:i:s', $expiresAt);
    $save = $pdo->prepare("UPDATE payments SET status = 'pending', checkout_url = ?, provider_reference = ?, checkout_expires_at = ? WHERE id = ? AND status = 'initializing'");
    $save->execute([$checkoutUrl, $providerReference !== '' ? $providerReference : null, $expiresAtSql, $paymentId]);
    $paymentQuery = $pdo->prepare('SELECT * FROM payments WHERE id = ?'); $paymentQuery->execute([$paymentId]);
    sendJson(true, featurePaymentPayload($paymentQuery->fetch()), 'Secure checkout is ready.', 201);
}

function featureVerifyPayment(PDO $pdo, array $buyer, int $paymentId): never
{
    $statement = $pdo->prepare('SELECT * FROM payments WHERE id = ? AND buyer_id = ? LIMIT 1');
    $statement->execute([$paymentId, (int)$buyer['id']]); $payment = $statement->fetch();
    if (!$payment) fail(404, 'Payment was not found.');
    if ($payment['status'] === 'success') sendJson(true, featurePaymentPayload($payment), 'Payment is verified.');
    if (!in_array($payment['status'], ['pending', 'initializing'], true)) sendJson(true, featurePaymentPayload($payment), 'This payment attempt is no longer active.');
    $reference = (string)($payment['provider_reference'] ?: $payment['merchant_reference']);
    $result = featureChapaRequest('GET', '/payments/' . rawurlencode($reference) . '/verify');
    if ($result['httpCode'] === 0) fail(503, 'Could not reach Chapa to verify yet. Please try again.');
    $data = $result['data']['data'] ?? [];
    if ($result['httpCode'] < 200 || $result['httpCode'] >= 300 || !is_array($data)) fail(502, 'Chapa verification is temporarily unavailable.');
    $providerStatus = strtoupper((string)($data['status'] ?? ''));
    if ($providerStatus === 'SUCCESS') {
        $actualAmount = filter_var($data['amount'] ?? null, FILTER_VALIDATE_INT);
        $actualCurrency = strtoupper((string)($data['currency'] ?? ''));
        $actualMerchant = (string)($data['merchant_reference'] ?? $data['tx_ref'] ?? '');
        if ($actualAmount === false || $actualAmount !== (int)$payment['amount_minor'] || $actualCurrency !== (string)$payment['currency'] || !hash_equals((string)$payment['merchant_reference'], $actualMerchant)) {
            fail(409, 'The provider verification details do not match this checkout. No order was released to the farmer.');
        }
        featureFinalizePayment($pdo, $paymentId, 'success');
    } elseif (in_array($providerStatus, ['FAILED', 'CANCELLED', 'INCOMPLETE', 'BLOCKED'], true)) {
        featureFinalizePayment($pdo, $paymentId, strtolower($providerStatus) === 'blocked' ? 'failed' : strtolower($providerStatus));
    }
    $fresh = $pdo->prepare('SELECT * FROM payments WHERE id = ?'); $fresh->execute([$paymentId]);
    sendJson(true, featurePaymentPayload($fresh->fetch()), $providerStatus === 'SUCCESS' ? 'Payment verified.' : 'Payment status refreshed.');
}

function featureRefundOrder(PDO $pdo, int $orderId, int $paymentId, float $amountETB): array
{
    $config = featureConfig();
    if (trim((string)($config['chapa_secret_key'] ?? '')) === '') fail(503, 'A paid order cannot be rejected until the Chapa refund key is configured.');
    $amountMinor = (int)round($amountETB * 100);
    if ($amountMinor < 100) fail(422, 'The refund amount is below Chapa minimum. Contact the administrator.');
    $paymentQuery = $pdo->prepare('SELECT provider_reference, merchant_reference FROM payments WHERE id = ?');
    $paymentQuery->execute([$paymentId]); $payment = $paymentQuery->fetch();
    if (!$payment) fail(409, 'The payment record for this order is missing.');
    $merchantReference = 'RF' . substr(hash('sha256', 'order:' . $orderId), 0, 18);
    $idempotencyKey = 'agri-refund-order-' . $orderId;
    $result = featureChapaRequest('POST', '/refunds', [
        'payment_reference' => (string)($payment['provider_reference'] ?: $payment['merchant_reference']),
        'amount' => $amountMinor,
        'reason' => 'Farmer rejected order ' . $orderId,
        'merchant_reference' => $merchantReference,
        'meta' => ['order_id' => (string)$orderId],
    ], $idempotencyKey);
    if ($result['httpCode'] === 0 || $result['httpCode'] < 200 || $result['httpCode'] >= 300) fail(502, 'Chapa could not start the refund. The order was left unchanged; the farmer can retry.');
    $data = $result['data']['data'] ?? [];
    if (!is_array($data) || empty($data['chapa_reference'])) fail(502, 'Chapa did not confirm that a refund was created. The order was left unchanged.');
    $insert = $pdo->prepare('INSERT INTO refunds (payment_id, order_id, amount_minor, merchant_reference, provider_reference, status) VALUES (?, ?, ?, ?, ?, ?)');
    try {
        $insert->execute([$paymentId, $orderId, $amountMinor, $merchantReference, (string)$data['chapa_reference'], strtolower((string)($data['status'] ?? 'PENDING')) === 'success' ? 'success' : 'pending']);
    } catch (PDOException $exception) {
        if ($exception->getCode() !== '23000') throw $exception;
        $existing = $pdo->prepare('SELECT status, provider_reference FROM refunds WHERE order_id = ?');
        $existing->execute([$orderId]);
        $row = $existing->fetch();
        if (!$row) throw $exception;
        return ['status' => (string)$row['status'], 'reference' => (string)$row['provider_reference']];
    }
    return ['status' => strtolower((string)($data['status'] ?? 'PENDING')) === 'success' ? 'success' : 'pending', 'reference' => (string)$data['chapa_reference']];
}

function featureVerifyRefund(PDO $pdo, array $buyer, int $orderId): never
{
    $statement = $pdo->prepare(
        'SELECT r.id AS refund_id, r.status AS refund_status, r.provider_reference '
        . 'FROM orders o JOIN refunds r ON r.order_id = o.id WHERE o.id = ? AND o.buyer_id = ? LIMIT 1'
    );
    $statement->execute([$orderId, (int)$buyer['id']]); $refund = $statement->fetch();
    if (!$refund) fail(404, 'Refund record was not found for this order.');
    if ($refund['refund_status'] === 'pending') {
        $reference = trim((string)$refund['provider_reference']);
        if ($reference === '') fail(409, 'The payment provider reference is not available yet.');
        $result = featureChapaRequest('GET', '/refunds/' . rawurlencode($reference) . '/verify');
        if ($result['httpCode'] === 0) fail(503, 'Could not reach Chapa to check the refund. Please try again.');
        $data = $result['data']['data'] ?? [];
        if ($result['httpCode'] < 200 || $result['httpCode'] >= 300 || !is_array($data)) fail(502, 'Chapa refund verification is temporarily unavailable.');
        $status = strtolower((string)($data['status'] ?? 'pending'));
        if (!in_array($status, ['success', 'failed', 'pending'], true)) $status = 'pending';
        $update = $pdo->prepare('UPDATE refunds SET status = ? WHERE id = ?');
        $update->execute([$status, (int)$refund['refund_id']]);
        if ($status === 'success') featureSendPush($pdo, (int)$buyer['id'], 'Refund completed', 'The provider confirmed the refund for order ' . $orderId . '.', 'refund', (string)$orderId);
    }
    $order = $pdo->prepare('SELECT id, buyer_id, farmer_id, status, total_etb, created_at FROM orders WHERE id = ?');
    $order->execute([$orderId]);
    sendJson(true, orderPayload($pdo, $order->fetch()), 'Refund status refreshed.');
}

function handleFeatureRoute(PDO $pdo, string $method, string $route, array $body): bool
{
    if ($route !== '/health') featureExpirePendingPayments($pdo);
    if ($route === '/payments/checkout' && $method === 'POST') {
        $buyer = currentUser($pdo); requireRole($buyer, ['buyer']);
        featureCreateCheckout($pdo, $buyer, $body);
    }
    if (preg_match('#^/payments/(\d+)/verify$#', $route, $matches) && $method === 'POST') {
        $buyer = currentUser($pdo); requireRole($buyer, ['buyer']);
        featureVerifyPayment($pdo, $buyer, (int)$matches[1]);
    }
    if (preg_match('#^/payments/(\d+)$#', $route, $matches) && $method === 'GET') {
        $actor = currentUser($pdo);
        $statement = $pdo->prepare('SELECT * FROM payments WHERE id = ? AND buyer_id = ?');
        $statement->execute([(int)$matches[1], (int)$actor['id']]); $payment = $statement->fetch();
        if (!$payment) fail(404, 'Payment was not found.');
        sendJson(true, featurePaymentPayload($payment));
    }
    if (preg_match('#^/orders/(\d+)/refund/verify$#', $route, $matches) && $method === 'POST') {
        $buyer = currentUser($pdo); requireRole($buyer, ['buyer']);
        featureVerifyRefund($pdo, $buyer, (int)$matches[1]);
    }
    if ($route === '/orders' && $method === 'POST') {
        $buyer = currentUser($pdo); requireRole($buyer, ['buyer']);
        fail(410, 'Use the secure payment checkout to place an order.');
    }

    if ($route === '/notifications/token' && $method === 'POST') {
        $actor = currentUser($pdo); $token = requiredString($body, 'token', 4096);
        $hash = hash('sha256', $token);
        $statement = $pdo->prepare('INSERT INTO fcm_tokens (user_id, token, token_hash) VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE user_id = VALUES(user_id), token = VALUES(token), updated_at = CURRENT_TIMESTAMP');
        $statement->execute([(int)$actor['id'], $token, $hash]);
        sendJson(true, true, 'Device notifications are registered.');
    }
    if ($route === '/notifications/token/remove' && $method === 'POST') {
        $actor = currentUser($pdo); $token = requiredString($body, 'token', 4096);
        $statement = $pdo->prepare('DELETE FROM fcm_tokens WHERE user_id = ? AND token_hash = ?');
        $statement->execute([(int)$actor['id'], hash('sha256', $token)]);
        sendJson(true, true, 'Device notifications are unregistered.');
    }
    if ($route === '/notifications' && $method === 'GET') {
        $actor = currentUser($pdo);
        $statement = $pdo->prepare('SELECT id, title, body, notification_type AS type, reference_id AS referenceId, read_at AS readAt, created_at AS createdAt FROM notifications WHERE user_id = ? ORDER BY created_at DESC, id DESC LIMIT 100');
        $statement->execute([(int)$actor['id']]);
        $rows = array_map(static function (array $row): array {
            return ['id' => (string)$row['id'], 'title' => $row['title'], 'body' => $row['body'], 'type' => $row['type'], 'referenceId' => $row['referenceId'], 'readAt' => $row['readAt'], 'createdAt' => $row['createdAt']];
        }, $statement->fetchAll());
        sendJson(true, $rows);
    }
    if (preg_match('#^/notifications/(\d+)$#', $route, $matches) && $method === 'PATCH') {
        $actor = currentUser($pdo);
        $statement = $pdo->prepare('UPDATE notifications SET read_at = COALESCE(read_at, NOW()) WHERE id = ? AND user_id = ?');
        $statement->execute([(int)$matches[1], (int)$actor['id']]);
        if ($statement->rowCount() === 0) {
            $check = $pdo->prepare('SELECT id FROM notifications WHERE id = ? AND user_id = ?'); $check->execute([(int)$matches[1], (int)$actor['id']]);
            if (!$check->fetch()) fail(404, 'Notification was not found.');
        }
        sendJson(true, true, 'Notification marked as read.');
    }

    if ($route === '/conversations' && $method === 'POST') {
        $buyer = currentUser($pdo); requireRole($buyer, ['buyer']);
        $productId = filter_var($body['productId'] ?? null, FILTER_VALIDATE_INT);
        if (!$productId) fail(422, 'Choose a product to start a conversation.');
        $product = $pdo->prepare("SELECT p.id, p.name, p.seller_id, u.display_name AS farmer_name FROM products p JOIN users u ON u.id = p.seller_id WHERE p.id = ? AND p.status = 'published' AND u.is_active = 1 AND u.role = 'farmer'");
        $product->execute([(int)$productId]); $row = $product->fetch();
        if (!$row) fail(404, 'That product is unavailable.');
        if ((int)$row['seller_id'] === (int)$buyer['id']) fail(422, 'You cannot message yourself about your own product.');
        $create = $pdo->prepare('INSERT INTO conversations (product_id, buyer_id, farmer_id) VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE id = LAST_INSERT_ID(id)');
        $create->execute([(int)$productId, (int)$buyer['id'], (int)$row['seller_id']]);
        $id = (int)$pdo->lastInsertId();
        if ($id === 0) { $lookup = $pdo->prepare('SELECT id FROM conversations WHERE product_id = ? AND buyer_id = ?'); $lookup->execute([(int)$productId, (int)$buyer['id']]); $id = (int)$lookup->fetchColumn(); }
        sendJson(true, ['id' => (string)$id, 'productId' => (string)$productId, 'productName' => $row['name'], 'otherUserName' => $row['farmer_name']], 'Conversation ready.', 201);
    }
    if ($route === '/conversations' && $method === 'GET') {
        $actor = currentUser($pdo);
        $statement = $pdo->prepare(
            'SELECT c.id, c.product_id, p.name AS product_name, '
            . 'CASE WHEN c.buyer_id = ? THEN s.display_name ELSE b.display_name END AS other_name, '
            . '(SELECT m.body FROM messages m WHERE m.conversation_id = c.id ORDER BY m.id DESC LIMIT 1) AS last_message, '
            . '(SELECT m.created_at FROM messages m WHERE m.conversation_id = c.id ORDER BY m.id DESC LIMIT 1) AS last_message_at, '
            . '(SELECT COUNT(*) FROM messages m WHERE m.conversation_id = c.id AND m.sender_id <> ? AND m.read_at IS NULL) AS unread_count '
            . 'FROM conversations c JOIN products p ON p.id = c.product_id JOIN users b ON b.id = c.buyer_id JOIN users s ON s.id = c.farmer_id '
            . 'WHERE c.buyer_id = ? OR c.farmer_id = ? ORDER BY COALESCE(c.last_message_at, c.created_at) DESC LIMIT 100'
        );
        $statement->execute([(int)$actor['id'], (int)$actor['id'], (int)$actor['id'], (int)$actor['id']]);
        $rows = array_map(static fn(array $row): array => [
            'id' => (string)$row['id'], 'productId' => (string)$row['product_id'], 'productName' => $row['product_name'],
            'otherUserName' => $row['other_name'], 'lastMessage' => (string)($row['last_message'] ?? ''),
            'lastMessageAt' => (string)($row['last_message_at'] ?? ''), 'unreadCount' => (int)$row['unread_count'],
        ], $statement->fetchAll());
        sendJson(true, $rows);
    }
    if (preg_match('#^/conversations/(\d+)/messages$#', $route, $matches)) {
        $actor = currentUser($pdo); $conversationId = (int)$matches[1];
        $conversation = $pdo->prepare('SELECT * FROM conversations WHERE id = ? AND (buyer_id = ? OR farmer_id = ?)');
        $conversation->execute([$conversationId, (int)$actor['id'], (int)$actor['id']]); $thread = $conversation->fetch();
        if (!$thread) fail(404, 'Conversation was not found.');
        if ($method === 'GET') {
            $afterId = max(0, (int)($_GET['after_id'] ?? 0));
            if ($afterId === 0) {
                $statement = $pdo->prepare('SELECT * FROM (SELECT id, sender_id, body, created_at FROM messages WHERE conversation_id = ? ORDER BY id DESC LIMIT 100) recent ORDER BY id ASC');
                $statement->execute([$conversationId]);
            } else {
                $statement = $pdo->prepare('SELECT id, sender_id, body, created_at FROM messages WHERE conversation_id = ? AND id > ? ORDER BY id ASC LIMIT 100');
                $statement->execute([$conversationId, $afterId]);
            }
            $rows = $statement->fetchAll();
            $read = $pdo->prepare('UPDATE messages SET read_at = COALESCE(read_at, NOW()) WHERE conversation_id = ? AND sender_id <> ? AND read_at IS NULL');
            $read->execute([$conversationId, (int)$actor['id']]);
            $data = array_map(static fn(array $row): array => [
                'id' => (string)$row['id'], 'senderId' => (string)$row['sender_id'], 'body' => $row['body'],
                'createdAt' => $row['created_at'], 'isMine' => (int)$row['sender_id'] === (int)$actor['id'],
            ], $rows);
            sendJson(true, ['conversationId' => (string)$conversationId, 'productName' => '', 'otherUserName' => '', 'messages' => $data]);
        }
        if ($method === 'POST') {
            $message = requiredString($body, 'body', 2000);
            $insert = $pdo->prepare('INSERT INTO messages (conversation_id, sender_id, body) VALUES (?, ?, ?)');
            $insert->execute([$conversationId, (int)$actor['id'], $message]);
            $messageId = (int)$pdo->lastInsertId();
            $touch = $pdo->prepare('UPDATE conversations SET last_message_at = NOW() WHERE id = ?'); $touch->execute([$conversationId]);
            $receiverId = (int)$thread['buyer_id'] === (int)$actor['id'] ? (int)$thread['farmer_id'] : (int)$thread['buyer_id'];
            featureSendPush($pdo, $receiverId, 'Message from ' . (string)$actor['display_name'], mb_substr($message, 0, 140), 'chat', (string)$conversationId);
            $row = $pdo->prepare('SELECT id, sender_id, body, created_at FROM messages WHERE id = ?'); $row->execute([$messageId]); $saved = $row->fetch();
            sendJson(true, ['id' => (string)$saved['id'], 'senderId' => (string)$saved['sender_id'], 'body' => $saved['body'], 'createdAt' => $saved['created_at'], 'isMine' => true], 'Message sent.', 201);
        }
    }

    if (preg_match('#^/orders/(\d+)$#', $route, $matches) && $method === 'PATCH') {
        $farmer = currentUser($pdo); requireRole($farmer, ['farmer']);
        $id = (int)$matches[1]; $newStatus = (string)($body['status'] ?? '');
        if (!in_array($newStatus, ['accepted', 'rejected', 'completed'], true)) fail(422, 'Choose accepted, rejected, or completed.');
        $pdo->beginTransaction();
        try {
            $statement = $pdo->prepare('SELECT id, buyer_id, farmer_id, status, total_etb FROM orders WHERE id = ? FOR UPDATE');
            $statement->execute([$id]); $order = $statement->fetch();
            if (!$order || (int)$order['farmer_id'] !== (int)$farmer['id']) fail(404, 'Order was not found.');
            $valid = ($order['status'] === 'pending' && in_array($newStatus, ['accepted', 'rejected'], true)) || ($order['status'] === 'accepted' && $newStatus === 'completed');
            if (!$valid) fail(409, 'That order status change is not allowed.');
            $paymentQuery = $pdo->prepare('SELECT p.id, p.status FROM payment_orders po JOIN payments p ON p.id = po.payment_id WHERE po.order_id = ? FOR UPDATE');
            $paymentQuery->execute([$id]); $payment = $paymentQuery->fetch();
            if ($payment && $payment['status'] !== 'success') fail(409, 'This order is not paid yet.');
            $refundStatus = '';
            if ($newStatus === 'rejected' && $payment) {
                $refund = featureRefundOrder($pdo, $id, (int)$payment['id'], (float)$order['total_etb']);
                $refundStatus = $refund['status'];
            }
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
        $notice = match ($newStatus) {
            'accepted' => 'The farmer accepted your order.',
            'completed' => 'Your order was marked completed.',
            default => $payment
                ? match ($refundStatus) {
                    'pending' => 'The farmer rejected the order. Your refund is processing.',
                    'success' => 'The farmer rejected the order and the refund is complete.',
                    default => 'The farmer rejected the order. Your refund needs support follow-up.',
                }
                : 'The farmer rejected the order and the reserved stock was released.',
        };
        featureSendPush($pdo, (int)$order['buyer_id'], 'Order ' . ucfirst($newStatus), $notice, 'order', (string)$id);
        $fresh = $pdo->prepare('SELECT id, buyer_id, farmer_id, status, total_etb, created_at FROM orders WHERE id = ?');
        $fresh->execute([$id]);
        sendJson(true, orderPayload($pdo, $fresh->fetch()), 'Order updated.');
    }

    return false;
}
