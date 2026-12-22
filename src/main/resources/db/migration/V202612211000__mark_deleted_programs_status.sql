-- =========================================================
-- 이미 삭제된 프로그램의 status를 DELETED로 맞춘다
-- - 지금까지 삭제는 deleted_at·deleted_by만 채우고 status는 그대로 두었다
-- - 코드에서 삭제 시 status=DELETED를 넣는 변경과 같은 배포에 포함
-- - 데이터만 바꾸며 스키마 변경은 없다
-- =========================================================

UPDATE `programs`
SET `status` = 'DELETED'
WHERE (`deleted_at` IS NOT NULL OR `deleted_by` IS NOT NULL)
  AND `status` <> 'DELETED';
