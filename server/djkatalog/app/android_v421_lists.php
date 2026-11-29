<?php
declare(strict_types=1);
/** DJ-KATALOG Android 4.2.1 — read-only first-party listings, same account cookie scope. */
require_once dirname(__DIR__).'/core.php';
header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: private, no-store');
header('X-Content-Type-Options: nosniff');
header('X-Frame-Options: DENY');
header("Content-Security-Policy: default-src 'none'; frame-ancestors 'none'");
function dj421_lists_reply(array $v,int $code=200):never{
 http_response_code($code);
 echo json_encode($v, JSON_UNESCAPED_UNICODE|JSON_UNESCAPED_SLASHES|JSON_INVALID_UTF8_SUBSTITUTE);
 exit;
}
try{
 if(($_SERVER['REQUEST_METHOD']??'')!=='GET')dj421_lists_reply(['ok'=>false,'error'=>'Tylko odczyt'],405);
 if(!str_contains((string)($_SERVER['HTTP_USER_AGENT']??''),'DJSTAGE_ANDROID_V4/'))dj421_lists_reply(['ok'=>false,'error'=>'Dostęp tylko przez aplikację'],403);
 if((string)($_SERVER['HTTP_X_DJK_APP']??'')!=='android-v301')dj421_lists_reply(['ok'=>false,'error'=>'Nieprawidłowe wywołanie'],403);
 dk_session();$p=dk_db();if(!dk_ready($p))dj421_lists_reply(['ok'=>false,'error'=>'Usługa chwilowo niedostępna'],503);
 $u=dk_user($p);
 if(!$u)dj421_lists_reply(['ok'=>false,'error'=>'Sesja konta DJ nie jest aktywna','reason'=>'SESSION_REQUIRED'],401);
 if(($u['status']??'')!=='APPROVED'||empty($u['email_verified_at']))dj421_lists_reply(['ok'=>false,'error'=>'Konto wymaga zatwierdzenia lub weryfikacji e-mail','reason'=>'APPROVAL_REQUIRED'],403);
 $uid=(int)$u['id'];$mode=(string)($_GET['mode']??'');
 if($mode==='inquiries'){
  $rows=dk_query($p,'SELECT id,kind,event_date,place,sender,message FROM dk_bookings WHERE user_id=? AND archived_at IS NULL ORDER BY id DESC LIMIT 100',[$uid])->fetchAll(PDO::FETCH_ASSOC);
  dj421_lists_reply(['ok'=>true,'items'=>$rows]);
 }
 if($mode==='bookings'){
  $rows=dk_query($p,"SELECT id,title,starts,place,status FROM dk_agenda WHERE user_id=? AND status IN ('PENDING','CONFIRMED') AND ends>=NOW() ORDER BY starts LIMIT 100",[$uid])->fetchAll(PDO::FETCH_ASSOC);
  dj421_lists_reply(['ok'=>true,'items'=>$rows]);
 }
 dj421_lists_reply(['ok'=>false,'error'=>'Nieznana lista'],400);
}catch(Throwable $e){error_log('DJ421 lists '.get_class($e));dj421_lists_reply(['ok'=>false,'error'=>'Błąd odczytu zaplecza. Sesja nie została zmieniona.'],503);}