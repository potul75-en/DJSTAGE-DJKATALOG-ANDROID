<?php
declare(strict_types=1);
/** DJ-KATALOG Android 4.2.1: authenticated order list and single-order Paynow verification.
 * The existing dk4_verify() is the ONLY activation path; signed webhook and Paynow API both required.
 * This file does NOT create payments, call payment-start, or set status itself.
 */
require_once dirname(__DIR__).'/core.php';
require_once dirname(__DIR__).'/promotions_lib.php';
header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: private, no-store');
header('X-Content-Type-Options: nosniff');
header('X-Frame-Options: DENY');
header("Content-Security-Policy: default-src 'none'; frame-ancestors 'none'");
function dj421p_reply(array $v,int $code=200):never {http_response_code($code);echo json_encode($v, JSON_UNESCAPED_UNICODE|JSON_UNESCAPED_SLASHES|JSON_INVALID_UTF8_SUBSTITUTE);exit;}
try {
 if (!str_contains((string)($_SERVER['HTTP_USER_AGENT']??''),'DJSTAGE_ANDROID_V4/') || (string)($_SERVER['HTTP_X_DJK_APP']??'')!=='android-v301') dj421p_reply(['ok'=>false,'error'=>'Dostęp tylko przez aplikację'],403);
 if (!in_array((string)($_SERVER['REQUEST_METHOD']??''),['GET','POST'],true)) dj421p_reply(['ok'=>false,'error'=>'Niedozwolona metoda'],405);
 dk_session();$p=dk_db();if(!dk_ready($p)||!dk4_ready($p)) dj421p_reply(['ok'=>false,'error'=>'Rejestr usług chwilowo niedostępny'],503);
 $u=dk_user($p);if(!$u)dj421p_reply(['ok'=>false,'error'=>'Wymagane logowanie','reason'=>'SESSION_REQUIRED'],401);
 if(($u['status']??'')!=='APPROVED'||empty($u['email_verified_at']))dj421p_reply(['ok'=>false,'error'=>'Konto wymaga zatwierdzenia i weryfikacji e-mail'],403);
 $uid=(int)$u['id'];$method=(string)($_SERVER['REQUEST_METHOD']??'GET');
 if($method==='POST'){
   $origin=(string)($_SERVER['HTTP_ORIGIN']??'');if($origin!==''&&$origin!=='https://djstage.pl')dj421p_reply(['ok'=>false,'error'=>'Nieprawidłowe pochodzenie'],403);
   $csrf=(string)($_POST['csrf']??'');if($csrf===''||!hash_equals((string)dk_csrf(),$csrf))dj421p_reply(['ok'=>false,'error'=>'Nieprawidłowy CSRF'],403);
   $id=filter_var($_POST['id']??null,FILTER_VALIDATE_INT,['options'=>['min_range'=>1]]);
   if($id===false||$id===null)dj421p_reply(['ok'=>false,'error'=>'Nieprawidłowe zamówienie'],422);
   $o=dk_query($p,'SELECT id,state,payment_id,environment FROM dk_service_orders WHERE id=? AND user_id=?',[(int)$id,$uid])->fetch(PDO::FETCH_ASSOC);
   if(!$o)dj421p_reply(['ok'=>false,'error'=>'Zamówienie niedostępne'],404);
   if($o['state']==='ACTIVE')dj421p_reply(['ok'=>true,'status'=>'ACTIVE','activated'=>true]);
   if(!in_array($o['state'],['REGISTERED','PREPARED'],true)||!$o['payment_id'])dj421p_reply(['ok'=>true,'status'=>(string)$o['state'],'activated'=>false]);
   // Existing operator implementation: validates payment ID, environment and signed webhook.
   // On missing webhook returns CONFIRMED_AWAITING_SIGNED_WEBHOOK without activation.
   $result=dk4_verify($p,(int)$id);
   $after=dk_query($p,'SELECT state,ends_at FROM dk_service_orders WHERE id=? AND user_id=?',[(int)$id,$uid])->fetch(PDO::FETCH_ASSOC);
   dj421p_reply(['ok'=>true,'status'=>(string)$after['state'],'verification'=>$result,'activated'=>$after['state']==='ACTIVE','ends_at'=>$after['ends_at']]);
 }
 $rows=dk_query($p,'SELECT id,kind,amount_grosz,days,environment,state,created_at,paid_at,ends_at,payment_id FROM dk_service_orders WHERE user_id=? ORDER BY id DESC LIMIT 40',[$uid])->fetchAll(PDO::FETCH_ASSOC);
 foreach($rows as &$row){$row['id']=(int)$row['id'];$row['amount_grosz']=(int)$row['amount_grosz'];$row['days']=(int)$row['days'];$row['can_check']=($row['state']==='REGISTERED'||$row['state']==='PREPARED')&&$row['payment_id']!==null;unset($row['payment_id']);}unset($row);
 dj421p_reply(['ok'=>true,'items'=>$rows]);
}catch(DomainException $e){dj421p_reply(['ok'=>false,'error'=>'Sprawdź dane zamówienia lub stan operatora'],422);}catch(Throwable $e){error_log('DJ421 payments '.get_class($e));dj421p_reply(['ok'=>false,'error'=>'Nie udało się potwierdzić statusu. Nie twórz ponownej płatności, sprawdź później.'],503);}