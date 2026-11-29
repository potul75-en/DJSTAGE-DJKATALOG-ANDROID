<?php
declare(strict_types=1);
/** Android DJ-KATALOG 4.2.1 independent mobile view. NO iOS include, NO SQL writes. */
require_once dirname(__DIR__).'/core.php';
header('Content-Type: text/html; charset=utf-8');
header('Cache-Control: private, no-store');
header('X-Content-Type-Options: nosniff');
header('X-Frame-Options: DENY');
header('Referrer-Policy: same-origin');
header("Content-Security-Policy: default-src 'none'; base-uri 'none'; object-src 'none'; script-src 'self'; style-src 'self'; img-src 'self' https: data:; connect-src 'self'; form-action 'self'; frame-ancestors 'none'");
if (!str_contains((string)($_SERVER['HTTP_USER_AGENT']??''),'DJSTAGE_ANDROID_V4/')) {
 http_response_code(403);exit('DJ-KATALOG — ekran aplikacji Android');
}
dk_session();
?><!doctype html><html lang="pl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover"><meta name="color-scheme" content="dark"><title>DJ-KATALOG</title><link rel="stylesheet" href="/djkatalog/app/android_v420.css?v=421"></head><body><div id="app" role="main"><div class="loading">DJ-KATALOG</div></div><script defer src="/djkatalog/app/android_v420.js?v=421"></script></body></html>