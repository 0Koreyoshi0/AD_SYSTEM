-- 种子数据（幂等：全部 INSERT IGNORE + 显式主键，可重复执行）
-- 统一演示密码 Admin@123（BCrypt $2a$10$，已用 BCryptPasswordEncoder 校验通过）

USE ad_platform;

INSERT IGNORE INTO member (id, member_code, member_name, member_type, contact, app_secret) VALUES
(1, 'M_PLATFORM_001', '投放平台', 'PLATFORM', 'platform@adput.local', 'platform_secret_dev_change_me'),
(2, 'M_MALL_001',     '优选商城', 'MERCHANT', 'mall@adput.local',     'mall_secret_dev_change_me'),
(3, 'M_NEWS_001',     '今日快讯', 'MEDIA',    'news@adput.local',     'news_secret_dev_change_me'),
(4, 'M_VIDEO_001',    '闪影视频', 'MEDIA',    'video@adput.local',    'video_secret_dev_change_me');

INSERT IGNORE INTO sys_user (id, member_id, username, password_hash, display_name, role) VALUES
(1, 1, 'admin',       '$2a$10$ppHBk1Dr6Qg3o0hZKEzpx.9bYlTONFOYyUG1l/R4ZauAuLnnTcemG', '系统管理员',   'ADMIN'),
(2, 2, 'advertiser1', '$2a$10$ppHBk1Dr6Qg3o0hZKEzpx.9bYlTONFOYyUG1l/R4ZauAuLnnTcemG', '优选商城投放', 'ADVERTISER'),
(3, 3, 'publisher1',  '$2a$10$ppHBk1Dr6Qg3o0hZKEzpx.9bYlTONFOYyUG1l/R4ZauAuLnnTcemG', '今日快讯主编', 'PUBLISHER'),
(4, 4, 'publisher2',  '$2a$10$ppHBk1Dr6Qg3o0hZKEzpx.9bYlTONFOYyUG1l/R4ZauAuLnnTcemG', '闪影视频主编', 'PUBLISHER');

INSERT IGNORE INTO media_site (id, member_id, site_code, site_name, site_url) VALUES
(1, 2, 'mall',  '优选商城', 'http://127.0.0.1:8080'),
(2, 3, 'news',  '今日快讯', 'http://127.0.0.1:8082'),
(3, 4, 'video', '闪影视频', 'http://127.0.0.1:8083');

INSERT IGNORE INTO ad_slot (id, media_site_id, slot_code, slot_name, page_type, form, width, height,
                            billing_default, capacity, floor_price, status) VALUES
(1, 2, 'news_banner',   '新闻首页横幅',   'home',   'BANNER',     728, 90,  'CPM', 1, 5.0000, 1),
(2, 2, 'news_sidebar',  '新闻详情侧边栏', 'detail', 'SIDEBAR',    300, 250, 'CPM', 1, 3.0000, 1),
(3, 3, 'video_preroll', '视频前贴片',     'feed',   'FEED_VIDEO', 640, 360, 'CPM', 1, 8.0000, 1),
(4, 3, 'video_feed',    '视频信息流',     'feed',   'FEED_VIDEO', 640, 360, 'CPC', 1, 0.5000, 1);

-- v1.1：广告位容量/开关（老库只补默认值，不覆盖媒体自己改过的状态）
UPDATE ad_slot SET capacity = 1 WHERE capacity IS NULL OR capacity <= 0;

-- 基线不含任何终端用户账号（消费者 / 读者 / 观众）与画像：
-- 演示时自己注册，才能验证「注册 → 点广告 → 绑定 → 个性化」整条链路。
-- 恢复基线用 scripts\reset-baseline.cmd。

-- 每个商品配一条广告：商品 N ↔ 广告 N（落地页 /product/N），全部 ONLINE、可投任意广告位。
INSERT IGNORE INTO advertiser_ad
(id, member_id, advertiser_id, title, description, creative_type, creative_url, landing_url,
 billing_type, bid_price, budget_total, budget_remaining, schedule_start, schedule_end,
 target_json, slot_codes, status, impressions, clicks) VALUES
(1, 2, 2, '旗舰手机 Pro 限时直降 800', '数码专场，旗舰机型现货', 'IMAGE',
 'https://picsum.photos/seed/ad1/728/90', 'http://127.0.0.1:5173/product/1',
 'CPM', 12.5000, 1000.0000, 1000.0000, '2026-01-01 00:00:00', '2027-12-31 23:59:59',
 '{"categoryIds":[],"keywords":["手机","旗舰机"]}', NULL, 'ONLINE', 108, 19),
(2, 2, 2, '轻薄本换新季 立省 600', '14 英寸轻薄本，学生办公两相宜', 'IMAGE',
 'https://picsum.photos/seed/ad2/728/90', 'http://127.0.0.1:5173/product/2',
 'CPC', 11.0000, 1000.0000, 1000.0000, '2026-01-01 00:00:00', '2027-12-31 23:59:59',
 '{"categoryIds":[],"keywords":["笔记本","轻薄本"]}', NULL, 'ONLINE', 16, 3),
(3, 2, 2, '纯棉 T 恤 第二件半价', '100% 纯棉，透气不闷汗', 'IMAGE',
 'https://picsum.photos/seed/ad3/728/90', 'http://127.0.0.1:5173/product/3',
 'CPC', 7.5000, 1000.0000, 1000.0000, '2026-01-01 00:00:00', '2027-12-31 23:59:59',
 '{"categoryIds":[],"keywords":["T恤","纯棉"]}', NULL, 'ONLINE', 24, 4),
(4, 2, 2, '夏季连衣裙 5 折', '当季新品，满 299 减 50', 'IMAGE',
 'https://picsum.photos/seed/ad4/728/90', 'http://127.0.0.1:5173/product/4',
 'CPC', 9.5000, 1000.0000, 1000.0000, '2026-01-01 00:00:00', '2027-12-31 23:59:59',
 '{"categoryIds":[],"keywords":["连衣裙","女装"]}', NULL, 'ONLINE', 42, 8),
(5, 2, 2, '厨房好物节 不粘锅专场', '少油易清洗，进店领券', 'IMAGE',
 'https://picsum.photos/seed/ad5/728/90', 'http://127.0.0.1:5173/product/5',
 'CPC', 8.0000, 1000.0000, 1000.0000, '2026-01-01 00:00:00', '2027-12-31 23:59:59',
 '{"categoryIds":[],"keywords":["炒锅","锅具"]}', NULL, 'ONLINE', 30, 5),
(6, 2, 2, '全棉四件套 换季直降 100', '亲肤面料，四季可用', 'IMAGE',
 'https://picsum.photos/seed/ad6/728/90', 'http://127.0.0.1:5173/product/6',
 'CPM', 9.0000, 1000.0000, 1000.0000, '2026-01-01 00:00:00', '2027-12-31 23:59:59',
 '{"categoryIds":[],"keywords":["四件套","家纺"]}', NULL, 'ONLINE', 20, 2),
(7, 2, 2, '旗舰平板 首发预约', '11 英寸 2K 屏，追剧办公两相宜', 'IMAGE',
 'https://picsum.photos/seed/ad7/728/90', 'http://127.0.0.1:5173/product/7',
 'CPM', 8.0000, 1000.0000, 1000.0000, '2026-01-01 00:00:00', '2027-12-31 23:59:59',
 '{"categoryIds":[],"keywords":["平板","2K屏"]}', NULL, 'ONLINE', 6, 0),
(8, 2, 2, '主动降噪耳机 新品上市', '长续航低延迟，通勤首选', 'IMAGE',
 'https://picsum.photos/seed/ad8/728/90', 'http://127.0.0.1:5173/product/8',
 'CPC', 6.5000, 1000.0000, 1000.0000, '2026-01-01 00:00:00', '2027-12-31 23:59:59',
 '{"categoryIds":[],"keywords":["耳机","降噪"]}', NULL, 'ONLINE', 12, 2),
(9, 2, 2, '轻便运动鞋 满 300 减 60', '缓震回弹，日常通勤可穿', 'IMAGE',
 'https://picsum.photos/seed/ad9/728/90', 'http://127.0.0.1:5173/product/9',
 'CPC', 5.5000, 1000.0000, 1000.0000, '2026-01-01 00:00:00', '2027-12-31 23:59:59',
 '{"categoryIds":[],"keywords":["运动鞋","休闲"]}', NULL, 'ONLINE', 18, 3),
(10, 2, 2, '全自动咖啡机 家庭首选', '一键现磨，清晨不排队', 'IMAGE',
 'https://picsum.photos/seed/ad10/728/90', 'http://127.0.0.1:5173/product/10',
 'CPM', 10.0000, 1000.0000, 1000.0000, '2026-01-01 00:00:00', '2027-12-31 23:59:59',
 '{"categoryIds":[],"keywords":["咖啡机","咖啡"]}', NULL, 'ONLINE', 14, 2);

USE ad_mall;

INSERT IGNORE INTO merchant (id, merchant_name, username, password_hash, platform_member_code, platform_uid) VALUES
(1, '优选商城', 'malladmin', '$2a$10$ppHBk1Dr6Qg3o0hZKEzpx.9bYlTONFOYyUG1l/R4ZauAuLnnTcemG', 'M_MALL_001', 'U100001');

INSERT IGNORE INTO category (id, parent_id, name, sort) VALUES
(1, 0, '数码', 1), (2, 0, '服饰', 2), (3, 0, '家居', 3),
(4, 1, '手机', 1), (5, 1, '笔记本', 2),
(6, 2, '男装', 1), (7, 2, '女装', 2),
(8, 3, '厨房', 1), (9, 3, '家纺', 2);

INSERT IGNORE INTO product (id, merchant_id, name, category_id, keywords, price, cover_url, status) VALUES
(1, 1, '旗舰手机 Pro 12+256G', 4, '手机,旗舰机,数码', 4999.00, 'https://picsum.photos/seed/p1/400/400', 1),
(2, 1, '轻薄笔记本 14 英寸',    5, '笔记本,办公,数码', 5699.00, 'https://picsum.photos/seed/p2/400/400', 1),
(3, 1, '纯棉短袖 T 恤',        6, '男装,T恤,纯棉',     89.00,   'https://picsum.photos/seed/p3/400/400', 1),
(4, 1, '夏季碎花连衣裙',        7, '女装,连衣裙,夏',    259.00,  'https://picsum.photos/seed/p4/400/400', 1),
(5, 1, '不粘炒锅 32cm',        8, '厨房,锅具,炒锅',    199.00,  'https://picsum.photos/seed/p5/400/400', 1),
(6, 1, '全棉四件套',            9, '家纺,四件套,纯棉',  399.00,  'https://picsum.photos/seed/p6/400/400', 1),
(7, 1, '11 英寸平板电脑 2K 屏', 5, '平板,数码,办公',    3299.00,  'https://picsum.photos/seed/p7/400/400', 1),
(8, 1, '主动降噪蓝牙耳机',      4, '耳机,降噪,数码',    899.00,   'https://picsum.photos/seed/p8/400/400', 1),
(9, 1, '轻便运动鞋',            6, '运动鞋,男装,休闲',  399.00,   'https://picsum.photos/seed/p9/400/400', 1),
(10, 1, '全自动咖啡机',         8, '咖啡机,厨房,咖啡',  1299.00,  'https://picsum.photos/seed/p10/400/400', 1);

USE ad_news;

INSERT IGNORE INTO slot_page (id, page_type, slot_code, enabled) VALUES
(1, 'home', 'news_banner', 1),
(2, 'detail', 'news_sidebar', 1);

INSERT IGNORE INTO news_article (id, category, title, summary, content, cover_url, published_at) VALUES
(1,  '科技', '国产旗舰芯片发布，性能提升 30%', '新一代旗舰平台亮相', '正文内容占位。', 'https://picsum.photos/seed/n1/800/400',  NOW()),
(2,  '科技', 'AI 手机成新赛道，厂商集体押注', '端侧大模型落地', '正文内容占位。', 'https://picsum.photos/seed/n2/800/400',  NOW()),
(3,  '科技', '折叠屏出货量首次破千万', '供应链成熟带来降价', '正文内容占位。', 'https://picsum.photos/seed/n3/800/400',  NOW()),
(4,  '科技', '笔记本换新周期来了吗', '轻薄本需求回暖', '正文内容占位。', 'https://picsum.photos/seed/n4/800/400',  NOW()),
(5,  '财经', '消费电子板块本周领涨', '资金关注度提升', '正文内容占位。', 'https://picsum.photos/seed/n5/800/400',  NOW()),
(6,  '财经', '电商大促数据出炉，客单价回升', '服饰与数码双增长', '正文内容占位。', 'https://picsum.photos/seed/n6/800/400',  NOW()),
(7,  '财经', '品牌广告预算向效果类迁移', '投放更看重转化', '正文内容占位。', 'https://picsum.photos/seed/n7/800/400',  NOW()),
(8,  '财经', '短视频电商增速放缓但更健康', '退货率下降', '正文内容占位。', 'https://picsum.photos/seed/n8/800/400',  NOW()),
(9,  '生活', '换季家居清单：四件套怎么选', '面料与支数科普', '正文内容占位。', 'https://picsum.photos/seed/n9/800/400',  NOW()),
(10, '生活', '厨房好物：不粘锅养护指南', '延长使用寿命', '正文内容占位。', 'https://picsum.photos/seed/n10/800/400', NOW()),
(11, '生活', '夏季穿搭：连衣裙的三条搭配思路', '通勤与度假两相宜', '正文内容占位。', 'https://picsum.photos/seed/n11/800/400', NOW()),
(12, '生活', '纯棉 T 恤选购避坑', '克重与工艺', '正文内容占位。', 'https://picsum.photos/seed/n12/800/400', NOW());

USE ad_video;

INSERT IGNORE INTO slot_page (id, page_type, slot_code, enabled) VALUES
(1, 'feed', 'video_preroll', 1),
(2, 'feed', 'video_feed', 1);

INSERT IGNORE INTO video (id, author, caption, cover_url, video_url, duration, like_cnt) VALUES
(1,  '数码老王', '旗舰手机开箱 3 分钟看完', 'https://picsum.photos/seed/v1/640/360',  'https://cdn.example.com/v1.mp4', 180, 1200),
(2,  '数码老王', '轻薄本拆机：散热做对了吗', 'https://picsum.photos/seed/v2/640/360',  'https://cdn.example.com/v2.mp4', 240, 860),
(3,  '穿搭阿May', '一条连衣裙三种穿法', 'https://picsum.photos/seed/v3/640/360',    'https://cdn.example.com/v3.mp4', 150, 2300),
(4,  '穿搭阿May', '通勤穿搭 7 天不重样', 'https://picsum.photos/seed/v4/640/360',    'https://cdn.example.com/v4.mp4', 210, 1500),
(5,  '厨房小周', '不粘锅养护 5 个细节', 'https://picsum.photos/seed/v5/640/360',      'https://cdn.example.com/v5.mp4', 120, 640),
(6,  '厨房小周', '10 分钟快手早餐',     'https://picsum.photos/seed/v6/640/360',        'https://cdn.example.com/v6.mp4', 300, 3100),
(7,  '家居研究所', '四件套支数是什么',  'https://picsum.photos/seed/v7/640/360',         'https://cdn.example.com/v7.mp4', 195, 720),
(8,  '家居研究所', '卧室改造前后对比',  'https://picsum.photos/seed/v8/640/360',         'https://cdn.example.com/v8.mp4', 260, 1800),
(9,  '财经视角', '消费电子板块解读',    'https://picsum.photos/seed/v9/640/360',         'https://cdn.example.com/v9.mp4', 330, 540),
(10, '财经视角', '广告投放怎么算 ROI',  'https://picsum.photos/seed/v10/640/360',        'https://cdn.example.com/v10.mp4', 275, 980);
