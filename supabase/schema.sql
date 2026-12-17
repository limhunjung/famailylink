-- 부모님 안부 앱 Supabase 설정
-- Supabase 대시보드 > SQL Editor 에 통째로 붙여 넣고 Run 하세요.
-- 그 다음 Authentication > Sign In / Providers 에서 "Allow anonymous sign-ins" 를 켜야 합니다.

-- 부모님 폰 한 대당 한 줄. 최신 상태만 덮어씁니다(기록은 쌓지 않음).
create table if not exists public.devices (
  id              uuid primary key default auth.uid() references auth.users on delete cascade,
  pair_code       text not null unique,
  display_name    text,
  last_screen_on  timestamptz,
  last_unlock     timestamptz,
  last_heartbeat  timestamptz,
  latitude        double precision,
  longitude       double precision,
  accuracy_m      real,
  located_at      timestamptz,
  battery_pct     int,
  app_version     text,
  created_at      timestamptz not null default now()
);

-- 어떤 SunB님 폰이 어떤 부모님 폰을 볼 수 있는지.
create table if not exists public.viewers (
  device_id  uuid not null references public.devices on delete cascade,
  viewer_id  uuid not null default auth.uid() references auth.users on delete cascade,
  created_at timestamptz not null default now(),
  primary key (device_id, viewer_id)
);

-- SunB님 앱의 "지금 위치 요청" 버튼이 한 줄씩 넣습니다. 부모님 앱이 실시간으로 받아 위치를 올립니다.
create table if not exists public.location_requests (
  id           bigint generated always as identity primary key,
  device_id    uuid not null references public.devices on delete cascade,
  requested_by uuid not null default auth.uid() references auth.users on delete cascade,
  created_at   timestamptz not null default now()
);
create index if not exists location_requests_device_idx on public.location_requests (device_id, created_at desc);

alter table public.devices enable row level security;
alter table public.viewers enable row level security;
alter table public.location_requests enable row level security;

-- 부모님 폰: 자기 줄만 만들고 고치고 읽음
create policy "device owner" on public.devices
  for all to authenticated
  using (id = (select auth.uid())) with check (id = (select auth.uid()));

-- SunB님 폰: 연결된 기기만 읽음
create policy "viewer reads device" on public.devices
  for select to authenticated
  using (exists (select 1 from public.viewers v where v.device_id = devices.id and v.viewer_id = (select auth.uid())));

create policy "see own pairings" on public.viewers
  for select to authenticated
  using (viewer_id = (select auth.uid()) or device_id = (select auth.uid()));

create policy "viewer asks location" on public.location_requests
  for insert to authenticated
  with check (
    requested_by = (select auth.uid())
    and exists (select 1 from public.viewers v where v.device_id = location_requests.device_id and v.viewer_id = (select auth.uid()))
  );

create policy "device and asker read requests" on public.location_requests
  for select to authenticated
  using (device_id = (select auth.uid()) or requested_by = (select auth.uid()));

-- 연결 코드로 연결. 코드를 아는 사람만 연결할 수 있고, 코드 목록은 아무도 볼 수 없습니다.
create or replace function public.pair_device(code text)
returns uuid
language plpgsql
security definer
set search_path = public
as $$
declare
  d uuid;
begin
  if auth.uid() is null then
    raise exception 'not signed in';
  end if;
  select id into d from public.devices where pair_code = upper(code);
  if d is null then
    raise exception 'invalid pair code';
  end if;
  insert into public.viewers (device_id, viewer_id) values (d, auth.uid()) on conflict do nothing;
  return d;
end;
$$;
revoke all on function public.pair_device(text) from public, anon;
grant execute on function public.pair_device(text) to authenticated;

-- 오래된 위치 요청 정리(하루 지난 것). 원하면 Database > Cron 에서 매일 돌리세요.
create or replace function public.cleanup_location_requests()
returns void language sql security definer set search_path = public as $$
  delete from public.location_requests where created_at < now() - interval '1 day';
$$;
revoke all on function public.cleanup_location_requests() from public, anon, authenticated;

-- 실시간 알림 켜기
alter publication supabase_realtime add table public.location_requests;
