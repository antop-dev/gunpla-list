-- 메뉴얼의 무등급 값(ETC)을 제품과 같은 OTHER 로 통일한다
UPDATE manual
SET grade = 'OTHER'
WHERE grade = 'ETC';
