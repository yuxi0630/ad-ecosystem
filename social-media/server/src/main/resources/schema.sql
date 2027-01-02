CREATE TABLE IF NOT EXISTS visitors (
    id UUID PRIMARY KEY,
    consent VARCHAR(8) NOT NULL CHECK(consent IN ('granted','denied')),
    synced BOOLEAN NOT NULL DEFAULT false,
    pending_revoke BOOLEAN NOT NULL DEFAULT false,
    sync_state UUID,
    return_path VARCHAR(2048),
    state_expiry TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(24) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    nickname VARCHAR(24) NOT NULL,
    bio VARCHAR(100) NOT NULL DEFAULT ''
);
CREATE TABLE IF NOT EXISTS content_categories (name VARCHAR(60) PRIMARY KEY, position INTEGER NOT NULL UNIQUE);
ALTER TABLE users ADD COLUMN IF NOT EXISTS login_enabled BOOLEAN NOT NULL DEFAULT true;
ALTER TABLE users ADD COLUMN IF NOT EXISTS ad_subject UUID NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE users ADD COLUMN IF NOT EXISTS registration_channel VARCHAR(5) CHECK (registration_channel IN ('email','phone'));
ALTER TABLE users ADD COLUMN IF NOT EXISTS registration_recipient VARCHAR(254);
CREATE UNIQUE INDEX IF NOT EXISTS users_registration_contact_idx ON users(registration_channel,registration_recipient);
ALTER TABLE users ADD COLUMN IF NOT EXISTS registration_contact_published BOOLEAN NOT NULL DEFAULT false;
CREATE INDEX IF NOT EXISTS users_pending_ad_contact_idx ON users(id)
    WHERE registration_recipient IS NOT NULL AND NOT registration_contact_published;
CREATE TABLE IF NOT EXISTS posts (
    id BIGSERIAL PRIMARY KEY,
    owner_id BIGINT REFERENCES users(id),
    title VARCHAR(120) NOT NULL,
    category VARCHAR(60) NOT NULL REFERENCES content_categories(name),
    published_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    seed_author VARCHAR(80),
    seed_cover VARCHAR(1000) NOT NULL DEFAULT '',
    summary TEXT NOT NULL,
    body TEXT NOT NULL,
    image_type VARCHAR(20),
    image BYTEA,
    CHECK (owner_id IS NOT NULL OR seed_author IS NOT NULL),
    CHECK ((image IS NULL AND image_type IS NULL) OR (image IS NOT NULL AND image_type IS NOT NULL AND octet_length(image)<=1048576))
);
CREATE INDEX IF NOT EXISTS posts_category_time_idx ON posts(category,published_at DESC);
CREATE INDEX IF NOT EXISTS posts_owner_idx ON posts(owner_id,id DESC);
ALTER TABLE posts ADD COLUMN IF NOT EXISTS source_url VARCHAR(1000);
ALTER TABLE posts ADD COLUMN IF NOT EXISTS archived BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE posts ADD COLUMN IF NOT EXISTS editorial_revision SMALLINT NOT NULL DEFAULT 0;
ALTER TABLE posts ADD COLUMN IF NOT EXISTS tags TEXT[] NOT NULL DEFAULT '{}';
ALTER TABLE posts ADD COLUMN IF NOT EXISTS seed_likes INTEGER NOT NULL DEFAULT 0 CHECK (seed_likes >= 0);
ALTER TABLE posts ADD COLUMN IF NOT EXISTS seed_saves INTEGER NOT NULL DEFAULT 0 CHECK (seed_saves >= 0);
CREATE TABLE IF NOT EXISTS comments (
    id BIGSERIAL PRIMARY KEY,
    owner_id BIGINT NOT NULL REFERENCES users(id),
    post_id BIGINT NOT NULL REFERENCES posts(id),
    body VARCHAR(300) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS comments_post_idx ON comments(post_id,id DESC);
ALTER TABLE comments ADD COLUMN IF NOT EXISTS seed_key TEXT;
CREATE UNIQUE INDEX IF NOT EXISTS comments_seed_key_idx ON comments(seed_key);
CREATE TABLE IF NOT EXISTS post_reactions (
    user_id BIGINT NOT NULL REFERENCES users(id),
    post_id BIGINT NOT NULL REFERENCES posts(id),
    kind VARCHAR(5) NOT NULL CHECK (kind IN ('liked','saved')),
    PRIMARY KEY(user_id,post_id,kind)
);
CREATE INDEX IF NOT EXISTS post_reactions_post_kind_idx ON post_reactions(post_id,kind);

-- Fictional sample content for the standalone site.
INSERT INTO content_categories(name,position) VALUES
('城市',0),
('科技',1),
('生活',2),
('文化',3)
ON CONFLICT DO NOTHING;
INSERT INTO posts(id,title,category,seed_author,published_at,seed_cover,summary,body) VALUES
(1,'在城市的转角，遇见一小片安静','城市','林间的漫游笔记','2026-12-17 19:30:00+08:00','/visuals/lane-photo.jpg','巷子没以前热闹，倒是有两张椅子能歇脚。','下班绕进河湾那条小巷，发现靠墙的长椅下午晒得到太阳。以后给自己留十分钟，在这儿坐完再上楼。'),
(2,'给工作台做了一次减法','科技','陈一 · 日常观察','2026-12-17 13:45:00+08:00','/visuals/desk-photo.jpg','桌下终于能伸腿了。','拿三条魔术贴把充电线捆到了桌背，只留一根伸手就能碰到。键盘先往后推了一拳，刚好能摊开我那本总是找不到地方放的笔记本。'),
(3,'周末不赶路，去山里走走','生活','周予的生活手记','2026-12-17 11:12:00+08:00','/visuals/backpack-photo.jpg','没赶上第一班车，反而走了一条好看的路。','周六去走城郊的浅山。上坡有几段碎石，普通运动鞋还行，回程前在岔口喝完了最后半瓶水。下次带点咸口零食，山顶的冷风比我预期的大。'),
(4,'把一个下午留给阅读','文化','林间的漫游笔记','2026-12-17 08:25:00+08:00','/visuals/desk-photo.jpg','在靠窗的位置翻完了半本书。','书店只能听到磨咖啡和外头的雨声。我把正在看的那本塞回包里，借了前台放着的一本薄小说。书签上写着上一位读者最喜欢的章节，临走前我也留了一张。'),
(5,'巷口多了一张长椅','城市','林间的漫游笔记','2026-12-16 19:30:00+08:00','/visuals/lane-photo.jpg','认领了一小段回家的慢路。','巷口新添的椅子有靠背，午后阳光刚好照到三分之二。今天回来顺带吃完一个橘子，坐满五分钟才想起来回家做饭。'),
(6,'桌面整理后的第一杯咖啡','科技','陈一 · 日常观察','2026-12-16 13:45:00+08:00','/visuals/cup-photo.jpg','桌上少了东西，咖啡倒喝得更慢了。','杯子换成 260 毫升的小杯，一次冲完刚好装满。早上第一杯试着少闷蒸几秒，味道清一点，配牛奶反而更顺。'),
(7,'沿着河边散步，直到天色变暗','生活','周予的生活手记','2026-12-16 11:12:00+08:00','','沿着河走到三座桥才回头。','没有带耳机，听了一路自行车压过接缝的声音。折回来快到桥下时，放风筝的人开始收线，水面终于没有那么亮了。'),
(8,'遇见一本有手写批注的旧书','文化','林间的漫游笔记','2026-12-16 08:25:00+08:00','','借来的书里夹着半张公交票。','旧书摊买到一本散文集，第 47 页有一句话被画了两道线。夹的票已经褪色，能认出是去城北的线路。我把它留在原处，换了自己的书签。'),
(9,'早市里的城市烟火气','城市','林间的漫游笔记','2026-12-15 19:30:00+08:00','/visuals/lane-photo.jpg','早市九点之后还有一锅热豆浆。','绕到桂桥巷买葱油饼，遇见摊主抬出第二桶豆浆。排我前面的阿姨说等凉了加一勺红糖也好喝。我提回一袋，路上把饼掰成两半。'),
(10,'一盏好用的灯，足够照亮夜晚','科技','陈一 · 日常观察','2026-12-15 13:45:00+08:00','/visuals/lamp-photo.jpg','把台灯从右手边移到左前方，写字舒服很多。','开灯前先把屏幕往前折了一点，灯头压低后就几乎看不到反光了。晚上只开台灯还是会觉得背景太黑，最后把屋里的顶灯也调到最低档。'),
(11,'窗台上的植物抽出了新芽','生活','周予的生活手记','2026-12-15 11:12:00+08:00','','薄荷终于长了一对新叶。','盆沿靠窗那边每天都湿，我索性挪到里头一点。今天剪了两片放进热水，冬天能闻到薄荷味，已经很满足。'),
(12,'在展览里看见熟悉的街道','文化','林间的漫游笔记','2026-12-15 08:25:00+08:00','/visuals/lane-photo.jpg','展厅墙上居然有我家附近那条路。','画的是从榆树里往车站走的那段，连转角店铺卷帘门坏掉的一截都画出来了。我在长椅坐了十分钟，等下一拨人散掉才又凑近看了一次。'),
(13,'雨后街道的颜色','城市','林间的漫游笔记','2026-12-14 19:30:00+08:00','/visuals/lane-photo.jpg','雨停后用了日常没走过的那条小路。','雨水把路灯拖成一条长线，春天的石砖看起来像刚洗过。拍完以后才想起来鞋会进水，好在绕出去就是公交站。'),
(14,'让工具回到合适的位置','科技','陈一 · 日常观察','2026-12-14 13:45:00+08:00','/visuals/desk-photo.jpg','一个下午没在桌底找过充电线。','手机和耳机都改在左手边充电，白色线贴在浅桌板底下。把线贴牢之前先给插头留了点活动余量，昨天弯得太紧的时候手指都伸不进去。'),
(15,'用简单的食材认真做一顿饭','生活','周予的生活手记','2026-12-14 11:12:00+08:00','','用冰箱最后三样东西做了晚饭。','切一把小青菜，下两个蛋，前天剩的米饭一起倒进锅里翻。出锅加一点葱花，有足够一碗，盘子的另一半留给明早。'),
(16,'一本书，一次短暂的出走','文化','林间的漫游笔记','2026-12-14 08:25:00+08:00','','通勤地铁多坐一站也没察觉。','翻到小说最末那一小节，车门开了两次才想起抬头看站名。索性从下一站步行回去，沿路买了一杯热的。'),
(17,'城市里那些被保留下来的树','城市','林间的漫游笔记','2026-12-13 19:30:00+08:00','/visuals/lane-photo.jpg','路口那棵老树还在，只是多了一圈座椅。','原先的铁围栏撤掉了一半，树池边缘加宽，坐上去正好能看到卖花的人。我把自行车推过去，从另一面绕回家。')
ON CONFLICT (id) DO UPDATE SET
    seed_cover=EXCLUDED.seed_cover, summary=EXCLUDED.summary, body=EXCLUDED.body,
    published_at=EXCLUDED.published_at
WHERE posts.owner_id IS NULL AND posts.title=EXCLUDED.title
  AND posts.body LIKE '%但记录下来之后，就成了可以重新翻看的片刻。';
SELECT setval('posts_id_seq', GREATEST((SELECT max(id) FROM posts),(SELECT last_value FROM posts_id_seq)));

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
   (''feed'',''信息流广告'',''信息流'',''600×300'')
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
 ('feed','信息流广告','feed','ACTIVE')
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
ALTER TABLE posts ADD COLUMN IF NOT EXISTS admin_hidden BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE posts ADD COLUMN IF NOT EXISTS is_test_data BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE comments ADD COLUMN IF NOT EXISTS admin_hidden BOOLEAN NOT NULL DEFAULT false;

-- Exact, confirmed integration-test account. Never infer test data from generic names.
UPDATE users SET is_test_account=true,login_enabled=false,security_version=security_version+1
WHERE username='codex_browser_1228' AND NOT is_test_account
AND NOT EXISTS(SELECT 1 FROM website_administrators a WHERE a.user_id=users.id);
UPDATE users SET is_test_account=true,login_enabled=false,security_version=security_version+1
WHERE NOT is_test_account AND id IN (
 SELECT owner_id FROM posts WHERE title='联调临时动态：验证本人删除、评论隐藏与会话保持。测试结束后归档。'
) AND NOT EXISTS(SELECT 1 FROM website_administrators a WHERE a.user_id=users.id);
UPDATE posts SET is_test_data=true WHERE owner_id IN (SELECT id FROM users WHERE is_test_account)
OR title='联调临时动态：验证本人删除、评论隐藏与会话保持。测试结束后归档。';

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