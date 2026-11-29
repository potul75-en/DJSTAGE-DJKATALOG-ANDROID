<?php
declare(strict_types=1);
/** Read-only account state in SAME existing DJKATALOGSID and scope. */
require_once dirname(__DIR__).'/core.php';
header('Content-Type: application/json; charset=utf-8');header('Cache-Control: private, no-store');
header('X-Content-Type-Options: nosniff');header('X-Frame-Options: DENY');
header("Content-Security-Policy: default-src 'none'; frame-ancestors 'none'");
function android420_reply(array $x,int $status=200):never{http_response_code($status);echo json_encode($x,JSON_UNESCAPED_UNICODE|JSON_UNESCAPED_SLASHES|JSON_INVALID_UTF8_SUBSTITUTE);exit;}
try{
 if(!str_contains((string)($_SERVER['HTTP_USER_AGENT']??''),'DJSTAGE_ANDROID_V4/'))android420_reply(['ok'=>false,'error'=>'Tylko aplikacja Android'],403);
 if(($_SERVER['REQUEST_METHOD']??'GET')!=='GET')android420_reply(['ok'=>false,'error'=>'Tylko GET'],405);
 dk_session();$p=dk_db();if(!dk_ready($p))android420_reply(['ok'=>false,'error'=>'Serwer niedostępny'],503);
 $u=dk_user($p);
 android420_reply(['ok'=>true,'logged_in'=>(bool)$u,'approved'=>$u?(($u['status']??'')==='APPROVED'):false,'verified'=>$u?!empty($u['email_verified_at']):false,'stage_name'=>$u?(string)$u['stage_name']:null,'csrf'=>dk_csrf()]);
}catch(Throwable $e){error_log('DJAndroid420 state '.get_class($e));android420_reply(['ok'=>false,'error'=>'Nie można sprawdzić konta'],503);}