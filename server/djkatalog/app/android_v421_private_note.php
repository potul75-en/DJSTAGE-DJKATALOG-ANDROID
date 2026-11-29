<?php
declare(strict_types=1);
/** DJ-KATALOG Android 4.2.1 private agenda item: explicit private-only write. */
require_once dirname(__DIR__).'/core.php';
require_once dirname(__DIR__).'/agenda_lib.php';
header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: private, no-store');
header('X-Content-Type-Options: nosniff');
header('X-Frame-Options: DENY');
header("Content-Security-Policy: default-src 'none'; frame-ancestors 'none'");
function dj421_note_reply(array $v,int $code=200):never{http_response_code($code);echo json_encode($v,JSON_UNESCAPED_UNICODE|JSON_UNESCAPED_SLASHES|JSON_INVALID_UTF8_SUBSTITUTE);exit;}
try{
 if(($_SERVER['REQUEST_METHOD']??'')!=='POST')dj421_note_reply(['ok'=>false,'error'=>'Wymagany formularz'],405);
 if(!str_contains((string)($_SERVER['HTTP_USER_AGENT']??''),'DJSTAGE_ANDROID_V4/')||(string)($_SERVER['HTTP_X_DJK_APP']??'')!=='android-v301')dj421_note_reply(['ok'=>false,'error'=>'Dostęp tylko przez aplikację'],403);
 $origin=(string)($_SERVER['HTTP_ORIGIN']??'');if($origin!==''&&$origin!=='https://djstage.pl')dj421_note_reply(['ok'=>false,'error'=>'Nieprawidłowe pochodzenie żądania'],403);
 dk_session();$p=dk_db();if(!dk_ready($p)||!dk3_ready($p))dj421_note_reply(['ok'=>false,'error'=>'Terminarz chwilowo niedostępny'],503);
 $u=dk_user($p);if(!$u)dj421_note_reply(['ok'=>false,'error'=>'Wymagane logowanie'],401);
 if(($u['status']??'')!=='APPROVED'||empty($u['email_verified_at']))dj421_note_reply(['ok'=>false,'error'=>'Konto wymaga zatwierdzenia'],403);
 $csrf=(string)($_POST['csrf']??'');if($csrf===''||!hash_equals((string)dk_csrf(),$csrf))dj421_note_reply(['ok'=>false,'error'=>'Nieprawidłowy token formularza'],403);
 $date=(string)($_POST['date']??'');$title=trim((string)($_POST['title']??''));$notes=trim((string)($_POST['notes']??''));
 $dt=DateTimeImmutable::createFromFormat('!Y-m-d',$date,new DateTimeZone('Europe/Warsaw'));
 if(!$dt||$dt->format('Y-m-d')!==$date||mb_strlen($title)>180||$title===''||mb_strlen($notes)>5000||$notes==='')dj421_note_reply(['ok'=>false,'error'=>'Sprawdź datę, tytuł i treść notatki'],422);
 $start=$dt->setTime(12,0,0);$end=$start->modify('+1 hour');
 dk_query($p,"INSERT INTO dk_agenda (user_id,booking_id,title,starts,ends,place,client,phone,fee_grosz,notes,status,public_event,remind) VALUES (?,NULL,?,?,?,'','','',NULL,?,'PRIVATE',0,0)",[(int)$u['id'],$title,$start->format('Y-m-d H:i:s'),$end->format('Y-m-d H:i:s'),$notes]);
 dj421_note_reply(['ok'=>true,'status'=>'PRIVATE','public_event'=>false]);
}catch(Throwable $e){error_log('DJ421 note '.get_class($e));dj421_note_reply(['ok'=>false,'error'=>'Nie udało się zapisać prywatnej notatki'],503);}