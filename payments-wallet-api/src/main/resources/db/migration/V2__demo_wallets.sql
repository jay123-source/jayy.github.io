INSERT INTO app_user(id,username,password_hash,role) VALUES
('11111111-1111-4111-8111-111111111111','demo-sender','not-used-demo-only','CUSTOMER'),
('22222222-2222-4222-8222-222222222222','demo-recipient','not-used-demo-only','CUSTOMER');
INSERT INTO wallet(id,owner_id,currency,balance) VALUES
('aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa','11111111-1111-4111-8111-111111111111','NGN',100000.00),
('bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb','22222222-2222-4222-8222-222222222222','NGN',25000.00);
