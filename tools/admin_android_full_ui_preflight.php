<?php
declare(strict_types=1);
/** DJSTAGE Android full UI production dependency preflight: READ ONLY. */
ini_set('display_errors','0');
require __DIR__.'/bootstrap.php';
header('Content-Type: text/html; charset=utf-8');
header('Cache-Control: private, no-store');
header('X-Content-Type-Options: nosniff');
header('X-Frame-Options: DENY');
header("Content-Security-Policy: default-src 'none'; style-src 'unsafe-inline'; frame-ancestors 'none'");
if (!in_array((string)($_SERVER['HTTPS']??''),['on','1'],true)) {http_response_code(403);exit('HTTPS required');}
$who=me();
if (!$who || ($who['role']??'')!=='ADMIN') {http_response_code(403);exit('Access denied');}
function pre_h(string $v):string{return htmlspecialchars($v, ENT_QUOTES|ENT_SUBSTITUTE,'UTF-8');}
$paths=[
 'app-djkatalog/android_v410.php',
 'app-djkatalog/dj_app410.js',
 'app-djkatalog/ios_safari_v111.php',
 'app-djkatalog/dj_fullui402_api.php',
 'app-djkatalog/payment_return_android.php',
 'app-djkatalog/download/DJKATALOG-Android.apk',
 'djkatalog/index.php',
 'djkatalog/core.php',
 'djkatalog/app/api.php',
 'djkatalog/app/api_v301.php',
 'djkatalog/app/chat_v302.php',
 'djkatalog/app/slider_v310.php',
 'djkatalog/app/iphone/index.php',
 'djkatalog/agenda.php',
 'djkatalog/agenda_lib.php',
 'djkatalog/promotions.php',
 'djkatalog/promotions_lib.php',
 'djkatalog/meta_service_lib.php'
];
echo '<!doctype html><html lang="pl"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>DJ-KATALOG Audit</title><style>body{background:#061522;color:#eefafa;font:14px/1.6 system-ui;margin:20px auto;max-width:1050px;padding:0 16px}td,th{padding:10px;vertical-align:top;border-bottom:1px solid #276072;text-align:left;overflow-wrap:anywhere}table{border-collapse:collapse;width:100%}code{font-size:11px;word-break:break-all}.bad{color:#ffbbb0}.ok{color:#80f4d4}</style><h1>DJ-KATALOG Android — audyt zależności, TYLKO ODCZYT</h1><p>Bez SQL, logowania klientów, Paynow, modyfikacji plików, danych osobowych i sekretów. SHA-256 identyfikuje wersję, nie poświadcza działania.</p><table><tr><th>Plik</th><th>Stan</th><th>SHA-256</th></tr>';
foreach($paths as $path){
  $file=__DIR__.'/'.$path;
  $state=(!is_link($file)&&is_file($file)&&is_readable($file))?'FOUND':'MISSING';
  $sha=$state==='FOUND'?(string)hash_file('sha256',$file):'—';
  echo '<tr><td>'.pre_h($path).'</td><td class="'.($state==='FOUND'?'ok':'bad').'">'.pre_h($state).'</td><td><code>'.pre_h($sha).'</code></td></tr>';
}
echo '</table><p>Raport nie stanowi zgody na pełne wdrożenie. Po odczycie usuń publiczny plik audytu.</p></html>';
