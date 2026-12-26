-- 默认账号：admin / Admin@123（BCrypt strength=10）
MERGE INTO users (username, password_hash, display_name, enabled)
KEY (username)
VALUES ('admin', '$2a$10$R5RbjjFx8rtwokeM2rx/meJgsU1peiAcmdi73X2oBjkJk8tQNRz6e', '系统管理员', TRUE);
