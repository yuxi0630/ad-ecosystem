CREATE TABLE IF NOT EXISTS visitors (
    id UUID PRIMARY KEY,
    consent VARCHAR(8) NOT NULL CHECK(consent IN ('granted','denied')),
    synced BOOLEAN NOT NULL DEFAULT false,
    pending_revoke BOOLEAN NOT NULL DEFAULT false,
    sync_state UUID,
    return_path VARCHAR(2048),
    state_expiry TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS news_categories (name VARCHAR(60) PRIMARY KEY, position INTEGER NOT NULL UNIQUE);
CREATE TABLE IF NOT EXISTS articles (
    id BIGINT PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    category VARCHAR(60) NOT NULL REFERENCES news_categories(name),
    author VARCHAR(80) NOT NULL,
    published_at TIMESTAMPTZ NOT NULL,
    cover VARCHAR(1000) NOT NULL,
    summary TEXT NOT NULL,
    body TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS articles_category_time_idx ON articles(category,published_at DESC);
CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(24) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    ad_subject UUID NOT NULL DEFAULT gen_random_uuid()
);
ALTER TABLE users ADD COLUMN IF NOT EXISTS display_name VARCHAR(40);
CREATE TABLE IF NOT EXISTS article_likes (
    user_id BIGINT NOT NULL REFERENCES users(id),
    article_id BIGINT NOT NULL REFERENCES articles(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY(user_id,article_id)
);
CREATE INDEX IF NOT EXISTS article_likes_article_idx ON article_likes(article_id);
ALTER TABLE users ADD COLUMN IF NOT EXISTS login_enabled BOOLEAN NOT NULL DEFAULT true;
ALTER TABLE users ADD COLUMN IF NOT EXISTS registration_channel VARCHAR(5) CHECK (registration_channel IN ('email','phone'));
ALTER TABLE users ADD COLUMN IF NOT EXISTS registration_recipient VARCHAR(254);
CREATE UNIQUE INDEX IF NOT EXISTS users_registration_contact_idx ON users(registration_channel,registration_recipient);
ALTER TABLE users ADD COLUMN IF NOT EXISTS registration_contact_published BOOLEAN NOT NULL DEFAULT false;
CREATE INDEX IF NOT EXISTS users_pending_ad_contact_idx ON users(id)
    WHERE registration_recipient IS NOT NULL AND NOT registration_contact_published;
CREATE TABLE IF NOT EXISTS article_comments (
    id BIGSERIAL PRIMARY KEY,
    article_id BIGINT NOT NULL REFERENCES articles(id),
    user_id BIGINT NOT NULL REFERENCES users(id),
    body VARCHAR(300) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
ALTER TABLE article_comments ADD COLUMN IF NOT EXISTS seed_key TEXT;
CREATE UNIQUE INDEX IF NOT EXISTS article_comments_seed_key_idx ON article_comments(seed_key);
CREATE INDEX IF NOT EXISTS article_comments_article_idx ON article_comments(article_id,id DESC);
ALTER TABLE articles ADD COLUMN IF NOT EXISTS source_name VARCHAR(80);
ALTER TABLE articles ADD COLUMN IF NOT EXISTS source_url VARCHAR(1000);
ALTER TABLE articles ADD COLUMN IF NOT EXISTS archived BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE articles ADD COLUMN IF NOT EXISTS editorial_revision SMALLINT NOT NULL DEFAULT 0;
ALTER TABLE articles ADD COLUMN IF NOT EXISTS view_count BIGINT NOT NULL DEFAULT 0 CHECK (view_count >= 0);
ALTER TABLE articles ADD COLUMN IF NOT EXISTS tags TEXT[] NOT NULL DEFAULT '{}';

-- Fictional sample content for the standalone site.
INSERT INTO news_categories(name,position) VALUES
('城市',0),
('科技',1),
('生活',2),
('文化',3)
ON CONFLICT DO NOTHING;
INSERT INTO articles(id,title,category,author,published_at,cover,summary,body) VALUES
(1,'河湾社区把旧车库改成了便民修补站','城市','林间','2026-12-17 19:30:00+08:00','/visuals/lane-photo.jpg','缝补衣物和修伞在同一间屋里受理，工具也能按次借用。',E'周六上午，河湾社区的修补站开门时，门边已经挂着三把待修的伞。靠窗是缝纫桌，另一侧摆着自行车打气筒、六角扳手和几只零件盒。\n志愿者用纸签登记物品和取件时间。修坏拉链、补裤脚这些小活当天可以取回，需要配件的会提前和居民确认。'),
(2,'社区服务台试用电子叫号，柜台仍可人工登记','科技','陈一','2026-12-17 13:45:00+08:00','/visuals/desk-photo.jpg','手机和大字屏显示同一排队顺序，现场保留纸号。',E'在桥西街道的便民服务台，取号时可以选择短信提醒，也可以拿一张纸号。等候区的大字屏只显示号码与窗口，个人信息留在柜台系统里。\n试用首周，工作人员在入口保留了引导桌。忘带手机或看不到屏幕的居民，可以在这里登记并等候人工提醒。'),
(3,'冬天的香草怎么养，先把花盆挪离窗缝','生活','周予','2026-12-17 11:12:00+08:00','/visuals/cup-photo.jpg','育苗志愿者建议从光照、花盆排水和夜间温差三处检查。',E'薄荷和迷迭香在冬天长得慢，在窗台上却也可能被闷坏。社区园艺角的志愿者把几盆样苗放在同一排架子上，展示土壤湿度与叶片状态的差别。\n如果窗沿夜里会结露，可以把小盆往室内挪一掌宽。浇水前先掂一下盆重，顺手倒掉托盘里的积水。'),
(4,'街角书店开旧书交换桌，扉页夹着借阅故事','文化','许澄','2026-12-17 08:25:00+08:00','/visuals/desk-photo.jpg','想交换的书可以附一张便笺，交代它陪自己度过的那段时间。',E'桥南书店腾出临窗的一桌。店员把儿童读物、小说和散文分开放置，旁边放了一摞空白书签，方便读者给下一位主人留言。\n桌上一本旧地图集还留着前任读者画出的公交线路。有人挑走了地图集，也把一本旅行随笔放回原位。'),
(5,'老街换铺防滑砖，店铺门前留出临时步道','城市','林间','2026-12-16 19:30:00+08:00','/visuals/lane-photo.jpg','工程按照街坊和店铺的出入需求分段进行。',E'桂桥巷在菜市入口先换铺了一段防滑砖。施工围挡沿巷子分段布置，临时踏板接上店铺门口的台阶，送货的小推车也能缓慢通过。\n收工后，工人会把松动的边角贴上警示带。巷中的商家把当天绕行路线手写在白板上，放在两头路口。'),
(6,'从纸张到屏幕，护眼台灯该怎么摆','科技','陈一','2026-12-16 13:45:00+08:00','/visuals/desk-photo.jpg','灯的位置、屏幕反光和桌面的明暗差，比单纯调高亮度更值得留意。',E'工作坊让参与者在同一张书桌上试三种摆灯方式。右手写字的人把灯移到左前方后，笔尖周围的阴影短了不少。\n如果桌上还有屏幕，可以先把灯头调低，再检查屏幕是否出现灯珠反光。刚从暗处走到桌前时，留一点时间让眼睛适应。'),
(7,'河边步道补了三张长椅，散步有了歇脚处','生活','周予','2026-12-16 11:12:00+08:00','/visuals/lane-photo.jpg','新座椅分别靠近坡道转弯处、饮水点和桥下遮雨区。',E'河湾绿道靠近坡道的一段原来只有栏杆。新增的第一张长椅贴着墙根，给推婴儿车和使用轮椅的行人留下了并排停靠的空位。\n傍晚来散步的居民更喜欢桥下的那张。即使小雨，那里也能坐下来把鞋带系好，等同伴从后面赶到。'),
(8,'社区展览把旧照片放回原来的街口','文化','许澄','2026-12-16 08:25:00+08:00','/visuals/lane-photo.jpg','观众可沿图注中的路线寻找同一处街景。',E'在榆树里活动室，一面墙按照街道顺序挂起居民捐来的旧照片。每张底下都有手写说明，标着拍摄方向或当年能辨认的商铺。\n有观众在照片里找到父亲常去的修鞋摊。活动结束前，组织者会把现场补充的信息抄进图册，与捐赠人一起核对。'),
(9,'邻里菜圃增设雨水桶，每周轮值浇一遍','城市','林间','2026-12-15 19:30:00+08:00','/visuals/lane-photo.jpg','住户认领小块种植地，工具和用水统一放在入口。',E'菜圃入口多了两只带盖的雨水桶，旁边贴着轮值表。居民挑选愿意照看的菜畦，剩下的留给来参加亲子活动的小朋友。\n冬天用水量少，园艺志愿者每周查看一次桶盖和水位。温度偏低时，他们会推迟傍晚浇水，免得步道湿滑。'),
(10,'旧电脑清理周，先把重要文件备份两份','科技','陈一','2026-12-15 13:45:00+08:00','/visuals/desk-photo.jpg','社区志愿者提供基本检查和备份指导。',E'带到服务台的旧电脑多半还能开机。志愿者先请机主列出想保留的照片和文档，再确认本地硬盘与移动硬盘都能读到同一份文件。\n设备离开家门前，最好先退出浏览器和云盘账号。现场需要输入密码的步骤，由机主自己完成。'),
(11,'一杯手冲从哪里开始，器具少反而好上手','生活','周予','2026-12-15 11:12:00+08:00','/visuals/cup-photo.jpg','社区咖啡课从称豆、分次注水与观察流速三个动作练起。',E'活动室里只摆了滤杯、电子秤和几把普通水壶。参与者先用同一种豆子各练一杯，再比较注水速度改变后杯里的味道。\n课后发下来的记录卡留有粉量、水量和时间三栏。第一次在家试做，记住一组自己喝得舒服的比例就够了。'),
(12,'借书路线缩短了，通勤路上也能顺手还书','文化','许澄','2026-12-15 08:25:00+08:00','/visuals/desk-photo.jpg','桥南阅览室把还书箱挪到入口，晚归居民仍能使用。',E'过去借书归还要穿过活动室才能到桌前，碰上排练常常要绕路。现在入口多了一只带缓冲垫的还书箱，台账由工作人员每天固定时间更新。\n箱旁的提示牌注明了适用书目。附有光盘或存在破损的图书，仍需带到柜台办理。'),
(13,'公交站台移开广告架，雨天通行更宽了','城市','林间','2026-12-14 19:30:00+08:00','/visuals/lane-photo.jpg','调整后，排队区与盲道之间留出了连续的通行空间。',E'桥东站接近路口，两条线路共用候车棚。原先的立式广告架挤在候车口，下雨时撑伞的人容易和行人碰到。\n广告架挪至棚端后，站台刷出了新的候车边线。工作人员计划在早高峰观察一周，再决定是否调整地面指引。'),
(14,'共享工具柜加了图示，借还都能看懂','科技','陈一','2026-12-14 13:45:00+08:00','/visuals/desk-photo.jpg','借出前拍照核对配件，归还时按图摆放。',E'借锯子时最容易漏看防护罩，借起子时则常漏掉转接头。管理人员给每个盒盖贴了配件轮廓图，取用和归还都可以对照。\n柜里不放大功率工具，剩下的小件按用途分格。借出记录只保留还需要联系的条目，归还后由当班人核销。'),
(15,'冬日午餐带去公司，一只杯子也能派上用场','生活','周予','2026-12-14 11:12:00+08:00','/visuals/cup-photo.jpg','提前把汤与干粮分开，午休短时更方便。',E'在社区备餐课上，老师先让大家挑选平时愿意带出门的容器。常见的带盖小杯可以装当顿要吃的蘸料，喝的热汤则放在专用的密封容器里。\n提前备餐时，把需要加热的部分单独收好。这样一到午休，脆口配菜仍能保留原来的口感。'),
(16,'街巷摄影小组把镜头对准晚归的人','文化','许澄','2026-12-14 08:25:00+08:00','/visuals/lane-photo.jpg','练习从夜间路灯下的光线和人行道构图开始。',E'这次拍摄从十字路口开始，经过菜市、公交站和两条窄巷。参与者先找稳定的光源，等待行人走到有剪影的位置。\n公开展出的照片会避开可辨认的路人面孔和私人车牌。大家把各自走过的路线标在同一张纸地图上。'),
(17,'从绕远到直达，口袋公园多开了一扇侧门','城市','林间','2026-12-13 19:30:00+08:00','/visuals/lane-photo.jpg','侧门与附近步行街连通，早市收摊前也能走通。',E'榆树里公园原来只有朝大路的一处入口，从背街过来的居民要沿围栏多走一段。新开的侧门接上背街，入口有短坡道。\n公园内的照明会按原时间开启，侧门旁补装了低位提示灯。开放后的首周，由巡园人员记录晚间人流再作调整。')
ON CONFLICT (id) DO UPDATE SET
    title=EXCLUDED.title, category=EXCLUDED.category, author=EXCLUDED.author,
    published_at=EXCLUDED.published_at, cover=EXCLUDED.cover, summary=EXCLUDED.summary, body=EXCLUDED.body
WHERE articles.cover='/visuals/scene.svg'
  AND articles.body LIKE '这是一篇用于界面开发的虚构内容。%本文仅为前端展示样例，不代表真实新闻事件。';

CREATE TABLE IF NOT EXISTS ad_receipts (
    delivery_id UUID PRIMARY KEY,
    viewer UUID NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL DEFAULT now()+interval '1 day'
);
CREATE INDEX IF NOT EXISTS ad_receipts_expires_idx ON ad_receipts(expires_at);

-- Only operations can grant website administration; public registration cannot.
CREATE TABLE IF NOT EXISTS website_administrators (
    user_id BIGINT PRIMARY KEY REFERENCES users(id),
    granted_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS publisher_authorization_grants (
    code UUID PRIMARY KEY,
    request_id UUID NOT NULL UNIQUE,
    username VARCHAR(64) NOT NULL,
    origin VARCHAR(500) NOT NULL,
    approved BOOLEAN NOT NULL,
    administrator_id BIGINT NOT NULL REFERENCES users(id),
    expires_at TIMESTAMPTZ NOT NULL DEFAULT now()+interval '2 minutes'
);

ALTER TABLE publisher_authorization_grants ADD COLUMN IF NOT EXISTS connection_token VARCHAR(36);
ALTER TABLE publisher_authorization_grants ADD COLUMN IF NOT EXISTS full_access BOOLEAN NOT NULL DEFAULT false;
CREATE TABLE IF NOT EXISTS media_registration_consents (
 request_id UUID PRIMARY KEY,connection_token VARCHAR(36) NOT NULL,
 administrator_id BIGINT NOT NULL REFERENCES users(id),authorized_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

ALTER TABLE media_registration_consents ADD COLUMN IF NOT EXISTS credential_version TIMESTAMPTZ;

-- Consent version zero denotes the former automatic opt-in; ask for an explicit choice after upgrade.
ALTER TABLE visitors ADD COLUMN IF NOT EXISTS consent_version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE visitors ADD COLUMN IF NOT EXISTS reported_version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE visitors ADD COLUMN IF NOT EXISTS consent_account UUID;

CREATE TABLE IF NOT EXISTS ad_event_outbox (
    event_id UUID PRIMARY KEY,
    delivery_id UUID NOT NULL,
    viewer UUID NOT NULL,
    kind VARCHAR(10) NOT NULL CHECK(kind IN ('impression','click')),
    occurred_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    status VARCHAR(8) NOT NULL DEFAULT 'PENDING' CHECK(status IN ('PENDING','SENT','REJECTED')),
    attempts INTEGER NOT NULL DEFAULT 0,
    next_attempt TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS ad_event_outbox_pending_idx ON ad_event_outbox(next_attempt) WHERE status='PENDING';

UPDATE visitors SET consent='denied',consent_version=1,synced=false WHERE pending_revoke AND consent_version=0;
CREATE INDEX IF NOT EXISTS visitors_consent_pending_idx ON visitors(pending_revoke DESC,id) WHERE consent_version>reported_version;

-- Registered users keep the existing default authorization; new registrations must explicitly submit the checkbox.
ALTER TABLE users ADD COLUMN IF NOT EXISTS advertising_allowed BOOLEAN NOT NULL DEFAULT true;
ALTER TABLE users ADD COLUMN IF NOT EXISTS advertising_version BIGINT NOT NULL DEFAULT 1;

-- Page positions are owned by the media, independently of platform ad slots.
ALTER TABLE media_registration_consents ADD COLUMN IF NOT EXISTS positions_allowed BOOLEAN NOT NULL DEFAULT true;
CREATE TABLE IF NOT EXISTS media_position_mounts(
 code VARCHAR(64) PRIMARY KEY,name VARCHAR(100) NOT NULL,format VARCHAR(12) NOT NULL,size VARCHAR(20)
);
ALTER TABLE media_position_mounts ADD COLUMN IF NOT EXISTS size VARCHAR(20);
CREATE TABLE IF NOT EXISTS media_position_catalog(id INTEGER PRIMARY KEY CHECK(id=1),version BIGINT NOT NULL DEFAULT 1);
INSERT INTO media_position_catalog(id) VALUES(1) ON CONFLICT DO NOTHING;
CREATE TABLE IF NOT EXISTS media_ad_positions(
 code VARCHAR(64) PRIMARY KEY,name VARCHAR(100) NOT NULL,mount_point VARCHAR(64) NOT NULL UNIQUE REFERENCES media_position_mounts(code),
 status VARCHAR(12) NOT NULL CHECK(status IN ('ACTIVE','DISABLED'))
);

-- Mount presets are the source of format and size. Keep existing position IDs and state.
DO '
DECLARE catalog_changed BOOLEAN;
BEGIN
 PERFORM id FROM media_position_catalog WHERE id=1 FOR UPDATE;
 WITH changed_presets AS (
  INSERT INTO media_position_mounts(code,name,format,size) VALUES
   (''banner'',''顶部横幅'',''横幅'',''1200×240''),
   (''sidebar'',''侧栏广告'',''侧边栏'',''300×250''),
   (''feed'',''信息流广告'',''信息流'',''600×300''),
   (''article-comments'',''评论区前（新闻详情）'',''信息流'',''600×300'')
  ON CONFLICT(code) DO UPDATE SET size=excluded.size
   WHERE media_position_mounts.size IS DISTINCT FROM excluded.size
  RETURNING code
 )
 SELECT EXISTS(SELECT 1 FROM changed_presets c JOIN media_ad_positions p ON p.mount_point=c.code) INTO catalog_changed;

 IF EXISTS (SELECT 1 FROM pg_attribute WHERE attrelid=''media_ad_positions''::regclass AND attname=''size'' AND NOT attisdropped) THEN
  UPDATE media_position_mounts m SET size=p.size FROM media_ad_positions p WHERE p.mount_point=m.code AND m.size IS NULL;
  IF EXISTS (SELECT 1 FROM media_ad_positions p JOIN media_position_mounts m ON m.code=p.mount_point WHERE p.format IS DISTINCT FROM m.format) THEN
   RAISE EXCEPTION ''Compare legacy ad position formats with mount presets before upgrading'';
  END IF;
  catalog_changed := catalog_changed OR EXISTS (
   SELECT 1 FROM media_ad_positions p JOIN media_position_mounts m ON m.code=p.mount_point WHERE p.size IS DISTINCT FROM m.size
  );
  ALTER TABLE media_ad_positions DROP COLUMN format, DROP COLUMN size;
 END IF;

 IF catalog_changed THEN
  UPDATE media_position_catalog SET version=version+1 WHERE id=1;
 END IF;
END;
';

INSERT INTO media_ad_positions(code,name,mount_point,status) VALUES
 ('banner','顶部横幅','banner','ACTIVE'),
 ('sidebar','侧栏广告','sidebar','ACTIVE'),
 ('feed','信息流广告','feed','ACTIVE'),
 ('article-comments','评论区前（新闻详情）','article-comments','ACTIVE')
ON CONFLICT DO NOTHING;

-- Account identity publication is scoped to the current platform credential.
ALTER TABLE users ADD COLUMN IF NOT EXISTS registration_contact_target VARCHAR(100);

-- Persistent login lockout and password-change session revocation.
ALTER TABLE users ADD COLUMN IF NOT EXISTS security_version BIGINT NOT NULL DEFAULT 0;
CREATE TABLE IF NOT EXISTS login_attempts (
 username VARCHAR(64) PRIMARY KEY,failures INTEGER NOT NULL DEFAULT 0 CHECK(failures>=0),
 locked_until TIMESTAMPTZ,last_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS login_attempts_expiry_idx ON login_attempts(last_attempt_at);

-- Author deletion (archived) and administrator moderation are independent states.
ALTER TABLE users ADD COLUMN IF NOT EXISTS is_test_account BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE articles ADD COLUMN IF NOT EXISTS admin_hidden BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE articles ADD COLUMN IF NOT EXISTS is_test_data BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE article_comments ADD COLUMN IF NOT EXISTS admin_hidden BOOLEAN NOT NULL DEFAULT false;

-- Exact, confirmed integration-test account. Never infer test data from generic names.
UPDATE users SET is_test_account=true,login_enabled=false,security_version=security_version+1
WHERE username='codex_browser_1228' AND NOT is_test_account
AND NOT EXISTS(SELECT 1 FROM website_administrators a WHERE a.user_id=users.id);
UPDATE articles SET is_test_data=true WHERE author='联调测试账号';

-- Login boundaries and retryable anonymous-history association.
ALTER TABLE visitors ADD COLUMN IF NOT EXISTS fresh_identity BOOLEAN NOT NULL DEFAULT false;
CREATE TABLE IF NOT EXISTS visitor_account_links (
 visitor_id UUID PRIMARY KEY REFERENCES visitors(id),
 account_subject UUID NOT NULL, account_version BIGINT NOT NULL,
 linked_at TIMESTAMPTZ NOT NULL, published_at TIMESTAMPTZ
);
-- A browser may have separate login boundaries for different accounts.
ALTER TABLE visitor_account_links DROP CONSTRAINT IF EXISTS visitor_account_links_pkey;
ALTER TABLE visitor_account_links ADD PRIMARY KEY(visitor_id,account_subject);