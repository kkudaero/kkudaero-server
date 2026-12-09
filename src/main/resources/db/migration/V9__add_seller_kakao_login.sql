ALTER TABLE sellers ALTER COLUMN email DROP NOT NULL;
ALTER TABLE sellers ALTER COLUMN password_hash DROP NOT NULL;
ALTER TABLE sellers ADD COLUMN kakao_id BIGINT;
ALTER TABLE sellers ADD CONSTRAINT uk_sellers_kakao_id UNIQUE (kakao_id);
