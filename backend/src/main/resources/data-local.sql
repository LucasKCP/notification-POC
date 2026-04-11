insert into tenant (id, code, name, status, created_at, updated_at)
values (1, 'bank-app', 'Bank App', 'ACTIVE', 100, 10000, current_timestamp, current_timestamp);

insert into admin_user (id, username, password_hash, status, created_at, updated_at)
values (1, 'admin', '$2y$10$pxO65ydEdT2IHwQcX2woV.r5oipiU2KGiqEgHSO3ZgnyQ0SRIDVAS', 'ACTIVE', current_timestamp, current_timestamp);

insert into admin_user_tenant (admin_user_id, tenant_id)
values (1, 1);

insert into recipient_contact (
  id, tenant_id, user_id, display_name, email, mobile_no, time_zone,
  email_opt_in, sms_opt_in, push_opt_in, status, created_at, updated_at
) values (
  1, 1, 'local-user-001', 'Local User', 'local@example.com', '+60111111111', 'UTC',
  true, true, true, 'ACTIVE', current_timestamp, current_timestamp
);

insert into device_token (
  id, tenant_id, user_id, platform, provider, device_id, token, status, last_seen_at, created_at, updated_at
) values (
  1, 1, 'local-user-001', 'ANDROID', 'FCM', 'local-device-001', 'local-token-001',
  'ACTIVE', current_timestamp, current_timestamp, current_timestamp
);
