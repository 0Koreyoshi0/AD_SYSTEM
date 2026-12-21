-- 每个商品配一条广告：商品 N ↔ 广告 N（落地页 /product/N），全部 ONLINE、可投任意广告位。
-- 定向用「关键词定向」而不是类目定向：类目会重叠（笔记本/平板同属类目5、T恤/运动鞋同属类目6、
-- 炒锅/咖啡机同属类目8），重叠时只能靠出价决胜，看平板会推成笔记本广告。
-- 关键词取商品自身关键词里「只属于该商品」的部分，做到一个商品只命中它自己的广告。
-- 幂等：先清空广告与占位绑定，再按固定 id 重建。

USE ad_platform;

DELETE FROM ad_slot_assignment;
DELETE FROM advertiser_ad;
ALTER TABLE advertiser_ad AUTO_INCREMENT = 1;

INSERT INTO advertiser_ad
(id, member_id, advertiser_id, title, description, creative_type, creative_url, landing_url,
 billing_type, bid_price, budget_total, budget_remaining, schedule_start, schedule_end,
 target_json, slot_codes, status, audit_by, audit_at, impressions, clicks) VALUES
(1, 2, 2, '旗舰手机 Pro 限时直降 800', '数码专场，旗舰机型现货', 'IMAGE',
 'https://picsum.photos/seed/ad1/728/90', 'http://127.0.0.1:5173/product/1',
 'CPM', 12.5000, 1000.0000, 1000.0000, '2026-01-01 00:00:00', '2027-12-31 23:59:59',
 '{"categoryIds":[],"keywords":["手机","旗舰机"]}', NULL, 'ONLINE', 1, NOW(), 108, 19),
(2, 2, 2, '轻薄本换新季 立省 600', '14 英寸轻薄本，学生办公两相宜', 'IMAGE',
 'https://picsum.photos/seed/ad2/728/90', 'http://127.0.0.1:5173/product/2',
 'CPC', 11.0000, 1000.0000, 1000.0000, '2026-01-01 00:00:00', '2027-12-31 23:59:59',
 '{"categoryIds":[],"keywords":["笔记本","轻薄本"]}', NULL, 'ONLINE', 1, NOW(), 16, 3),
(3, 2, 2, '纯棉 T 恤 第二件半价', '100% 纯棉，透气不闷汗', 'IMAGE',
 'https://picsum.photos/seed/ad3/728/90', 'http://127.0.0.1:5173/product/3',
 'CPC', 7.5000, 1000.0000, 1000.0000, '2026-01-01 00:00:00', '2027-12-31 23:59:59',
 '{"categoryIds":[],"keywords":["T恤","纯棉"]}', NULL, 'ONLINE', 1, NOW(), 24, 4),
(4, 2, 2, '夏季连衣裙 5 折', '当季新品，满 299 减 50', 'IMAGE',
 'https://picsum.photos/seed/ad4/728/90', 'http://127.0.0.1:5173/product/4',
 'CPC', 9.5000, 1000.0000, 1000.0000, '2026-01-01 00:00:00', '2027-12-31 23:59:59',
 '{"categoryIds":[],"keywords":["连衣裙","女装"]}', NULL, 'ONLINE', 1, NOW(), 42, 8),
(5, 2, 2, '厨房好物节 不粘锅专场', '少油易清洗，进店领券', 'IMAGE',
 'https://picsum.photos/seed/ad5/728/90', 'http://127.0.0.1:5173/product/5',
 'CPC', 8.0000, 1000.0000, 1000.0000, '2026-01-01 00:00:00', '2027-12-31 23:59:59',
 '{"categoryIds":[],"keywords":["炒锅","锅具"]}', NULL, 'ONLINE', 1, NOW(), 30, 5),
(6, 2, 2, '全棉四件套 换季直降 100', '亲肤面料，四季可用', 'IMAGE',
 'https://picsum.photos/seed/ad6/728/90', 'http://127.0.0.1:5173/product/6',
 'CPM', 9.0000, 1000.0000, 1000.0000, '2026-01-01 00:00:00', '2027-12-31 23:59:59',
 '{"categoryIds":[],"keywords":["四件套","家纺"]}', NULL, 'ONLINE', 1, NOW(), 20, 2),
(7, 2, 2, '旗舰平板 首发预约', '11 英寸 2K 屏，追剧办公两相宜', 'IMAGE',
 'https://picsum.photos/seed/ad7/728/90', 'http://127.0.0.1:5173/product/7',
 'CPM', 8.0000, 1000.0000, 1000.0000, '2026-01-01 00:00:00', '2027-12-31 23:59:59',
 '{"categoryIds":[],"keywords":["平板","2K屏"]}', NULL, 'ONLINE', 1, NOW(), 6, 0),
(8, 2, 2, '主动降噪耳机 新品上市', '长续航低延迟，通勤首选', 'IMAGE',
 'https://picsum.photos/seed/ad8/728/90', 'http://127.0.0.1:5173/product/8',
 'CPC', 6.5000, 1000.0000, 1000.0000, '2026-01-01 00:00:00', '2027-12-31 23:59:59',
 '{"categoryIds":[],"keywords":["耳机","降噪"]}', NULL, 'ONLINE', 1, NOW(), 12, 2),
(9, 2, 2, '轻便运动鞋 满 300 减 60', '缓震回弹，日常通勤可穿', 'IMAGE',
 'https://picsum.photos/seed/ad9/728/90', 'http://127.0.0.1:5173/product/9',
 'CPC', 5.5000, 1000.0000, 1000.0000, '2026-01-01 00:00:00', '2027-12-31 23:59:59',
 '{"categoryIds":[],"keywords":["运动鞋","休闲"]}', NULL, 'ONLINE', 1, NOW(), 18, 3),
(10, 2, 2, '全自动咖啡机 家庭首选', '一键现磨，清晨不排队', 'IMAGE',
 'https://picsum.photos/seed/ad10/728/90', 'http://127.0.0.1:5173/product/10',
 'CPM', 10.0000, 1000.0000, 1000.0000, '2026-01-01 00:00:00', '2027-12-31 23:59:59',
 '{"categoryIds":[],"keywords":["咖啡机","咖啡"]}', NULL, 'ONLINE', 1, NOW(), 14, 2);

-- 电商站广告镜像表：清空后由商家下次拉取平台列表时重建，避免标题/状态对不上
USE ad_mall;
DELETE FROM ad_ref;
