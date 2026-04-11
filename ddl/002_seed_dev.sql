insert into tenant (id, code, name, status, monthly_campaign_limit, monthly_message_limit, created_at, updated_at)
values
  (1, 'bank-app', 'Bank App', 'ACTIVE', 100, 10000, current_timestamp, current_timestamp),
  (2, 'wallet-app', 'Wallet App', 'ACTIVE', 100, 10000, current_timestamp, current_timestamp);

insert into admin_user (id, username, password_hash, status, created_at, updated_at)
values
  (1, 'admin', '$2y$10$pxO65ydEdT2IHwQcX2woV.r5oipiU2KGiqEgHSO3ZgnyQ0SRIDVAS', 'ACTIVE', current_timestamp, current_timestamp);

insert into admin_user_tenant (admin_user_id, tenant_id)
values
  (1, 1),
  (1, 2);

insert into recipient_contact (
  id, tenant_id, user_id, display_name, email, mobile_no, time_zone,
  email_opt_in, sms_opt_in, push_opt_in, status, created_at, updated_at
) values
  (1, 1, 'user-001', 'Alice Tan', 'alice@example.com', '+60111111111', 'UTC', true, true, true, 'ACTIVE', current_timestamp, current_timestamp),
  (2, 1, 'user-002', 'Retry Case', 'retry@example.com', '+60122222222', 'UTC', true, true, true, 'ACTIVE', current_timestamp, current_timestamp),
  (3, 1, 'user-003', 'Invalid Case', 'invalid@example.com', '+60133333333', 'UTC', true, true, true, 'ACTIVE', current_timestamp, current_timestamp),
  (4, 2, 'wallet-001', 'Wallet User', 'wallet@example.com', '+60144444444', 'UTC', true, false, true, 'ACTIVE', current_timestamp, current_timestamp);

insert into device_token (
  id, tenant_id, user_id, platform, provider, device_id, token, status, last_seen_at, created_at, updated_at
) values
  (1, 1, 'user-001', 'ANDROID', 'FCM', 'device-001', 'push-user-001', 'ACTIVE', current_timestamp, current_timestamp, current_timestamp),
  (2, 1, 'user-002', 'IOS', 'APNS', 'device-002', 'retry-push-user-002', 'ACTIVE', current_timestamp, current_timestamp, current_timestamp),
  (3, 1, 'user-003', 'ANDROID', 'FCM', 'device-003', 'invalid-push-user-003', 'ACTIVE', current_timestamp, current_timestamp, current_timestamp),
  (4, 2, 'wallet-001', 'ANDROID', 'FCM', 'device-004', 'push-wallet-001', 'ACTIVE', current_timestamp, current_timestamp, current_timestamp);

alter table tenant alter column id restart with 3;
alter table admin_user alter column id restart with 2;
alter table recipient_contact alter column id restart with 5;
alter table device_token alter column id restart with 5;
