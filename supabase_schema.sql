-- 静界 · 多设备同步（第一阶段：只共享记录）
-- 用法：Supabase 控制台 → 左侧 SQL Editor → New query → 整段粘进去 → Run。
-- 跑完只会多一张表 fg_event 和四条策略，不会碰 auth 自带的表。

create table if not exists public.fg_event (
    client_id    text primary key,           -- 设备 id + 本机自增 id，重复上传幂等
    user_id      uuid not null references auth.users (id) on delete cascade,
    device_id    text not null,              -- 8 位随机串，一台设备一个
    device_name  text not null,              -- 你在设置里填的名字：「我的平板」
    kind         text not null,              -- BLOCKED / PASSED / CLOSED / FOCUS
    package_name text not null default '',
    label        text not null default '',
    at_ms        bigint not null,            -- 事件发生时刻（毫秒时间戳）
    minutes      int not null default 0,     -- 只对 FOCUS 有意义
    created_at   timestamptz not null default now()
);

create index if not exists fg_event_user_at_idx on public.fg_event (user_id, at_ms desc);

-- 行级安全：每个人只看得到、只写得进自己的行。anon key 公开暴露也不影响别人。
alter table public.fg_event enable row level security;

drop policy if exists "fg_event select own" on public.fg_event;
create policy "fg_event select own" on public.fg_event
    for select using (auth.uid() = user_id);

drop policy if exists "fg_event insert own" on public.fg_event;
create policy "fg_event insert own" on public.fg_event
    for insert with check (auth.uid() = user_id);

drop policy if exists "fg_event update own" on public.fg_event;
create policy "fg_event update own" on public.fg_event
    for update using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- 可选：如果想让「另一台设备」也能删掉旧数据，再放开 delete
-- drop policy if exists "fg_event delete own" on public.fg_event;
-- create policy "fg_event delete own" on public.fg_event
--     for delete using (auth.uid() = user_id);

-- 顺手把保留期设成 90 天以外自动清（可删掉这段，客户端自己也会清本地镜像）
-- select cron.schedule('fg_event_prune', '30 4 * * *',
--   $$ delete from public.fg_event where at_ms < (extract(epoch from now()) * 1000 - 90*24*3600*1000) $$);