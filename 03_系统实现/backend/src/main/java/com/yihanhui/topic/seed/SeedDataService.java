package com.yihanhui.topic.seed;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yihanhui.topic.entity.Engagement;
import com.yihanhui.topic.entity.HotTopic;
import com.yihanhui.topic.entity.OperationLog;
import com.yihanhui.topic.entity.SysDictItem;
import com.yihanhui.topic.entity.SysUser;
import com.yihanhui.topic.entity.Topic;
import com.yihanhui.topic.mapper.EngagementMapper;
import com.yihanhui.topic.mapper.HotTopicMapper;
import com.yihanhui.topic.mapper.OperationLogMapper;
import com.yihanhui.topic.mapper.ScoreBatchMapper;
import com.yihanhui.topic.mapper.SysDictItemMapper;
import com.yihanhui.topic.mapper.SysUserMapper;
import com.yihanhui.topic.mapper.TopicMapper;
import com.yihanhui.topic.service.DictService;
import com.yihanhui.topic.service.ScoringService;
import com.yihanhui.topic.service.TopicService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

@Slf4j
@Component
@RequiredArgsConstructor
public class SeedDataService implements CommandLineRunner {
    private final SysUserMapper userMapper;
    private final SysDictItemMapper dictItemMapper;
    private final TopicMapper topicMapper;
    private final EngagementMapper engagementMapper;
    private final HotTopicMapper hotTopicMapper;
    private final OperationLogMapper operationLogMapper;
    private final ScoreBatchMapper scoreBatchMapper;
    private final PasswordEncoder passwordEncoder;
    private final TopicService topicService;
    private final DictService dictService;
    private final ScoringService scoringService;

    private final Random random = new Random(20261119L);
    private SysUser admin;
    private SysUser merchant;

    @Override
    public void run(String... args) {
        seedUsers();
        seedDicts();
        dictService.refresh();
        seedHotTopics();
        seedSampleTopics();
        seedSelfTopics();
        if (scoreBatchMapper.selectCount(null) == 0) {
            scoringService.recompute("IMPORT", admin.getId(), "演示数据初始化");
        }
        seedOperationLogs();
        log.info("Demo data ready: users={}, topics={}, engagements={}",
                userMapper.selectCount(null), topicMapper.selectCount(null), engagementMapper.selectCount(null));
    }

    private void seedUsers() {
        admin = userMapper.selectOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, "admin"));
        if (admin == null) {
            admin = user("admin", "Admin@123", "系统管理员", "ADMIN");
        }
        merchant = userMapper.selectOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, "merchant"));
        if (merchant == null) {
            merchant = user("merchant", "Shop@123", "小满服饰", "MERCHANT");
        }
        if (userMapper.selectOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, "merchant2")) == null) {
            user("merchant2", "Shop@123", "青禾食品", "MERCHANT");
        }
    }

    private SysUser user(String username, String password, String displayName, String role) {
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setDisplayName(displayName);
        user.setRole(role);
        user.setStatus("ENABLED");
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.insert(user);
        return user;
    }

    private void seedDicts() {
        if (dictItemMapper.selectCount(null) > 0) {
            return;
        }
        List<SysDictItem> items = new ArrayList<>();
        items.add(dict("PLATFORM", "XHS", "小红书", 1, "XHS"));
        items.add(dict("PLATFORM", "DY", "抖音", 2, "DY"));
        items.add(dict("PLATFORM", "WX", "视频号", 3, "WX"));

        items.add(dict("CATEGORY", "APPAREL", "服饰", 1, null));
        items.add(dict("CATEGORY", "FOOD", "食品饮料", 2, null));
        items.add(dict("CATEGORY", "HOME", "家居日用", 3, null));
        items.add(dict("CATEGORY", "BEAUTY", "美妆个护", 4, null));
        items.add(dict("CATEGORY", "BABY", "母婴", 5, null));

        items.add(dict("SCENE", "REVIEW", "测评", 1, null));
        items.add(dict("SCENE", "TUTORIAL", "教程", 2, null));
        items.add(dict("SCENE", "SCENARIO", "场景种草", 3, null));
        items.add(dict("SCENE", "STORY", "故事", 4, null));
        items.add(dict("SCENE", "UNBOXING", "开箱", 5, null));
        items.add(dict("SCENE", "LIST", "清单", 6, null));
        items.add(dict("SCENE", "OTHER", "其他", 7, null));

        items.add(dict("HOOK", "QUESTION", "提问", 1, null));
        items.add(dict("HOOK", "CONTRAST", "反差", 2, null));
        items.add(dict("HOOK", "PAIN_POINT", "痛点", 3, null));
        items.add(dict("HOOK", "BENEFIT", "利益点", 4, null));
        items.add(dict("HOOK", "SUSPENSE", "悬念", 5, null));
        items.add(dict("HOOK", "COMPARISON", "对比", 6, null));
        items.add(dict("HOOK", "OTHER", "其他", 7, null));

        items.add(dict("FOLLOWER_TIER", "LT1K", "1千以下", 1, null));
        items.add(dict("FOLLOWER_TIER", "T1K_10K", "1千–1万", 2, null));
        items.add(dict("FOLLOWER_TIER", "T10K_100K", "1万–10万", 3, null));
        items.add(dict("FOLLOWER_TIER", "GT100K", "10万以上", 4, null));

        for (SysDictItem item : items) {
            dictItemMapper.insert(item);
        }
    }

    private SysDictItem dict(String type, String code, String label, int sort, String extra) {
        SysDictItem item = new SysDictItem();
        item.setDictType(type);
        item.setItemCode(code);
        item.setItemLabel(label);
        item.setSortNo(sort);
        item.setExtraValue(extra);
        item.setEnabled(1);
        item.setCreatedAt(LocalDateTime.now());
        item.setUpdatedAt(LocalDateTime.now());
        return item;
    }

    private void seedHotTopics() {
        if (hotTopicMapper.selectCount(null) > 0) {
            return;
        }
        hot("秋冬通勤穿搭：一件外套三种场合", "XHS", "APPAREL",
                "从通勤、周末、约会三个场景拆同一件外套的搭配，强调一衣多穿。");
        hot("低糖零食测评：配料表到底怎么看", "XHS", "FOOD",
                "用配料表前三位和每100g糖含量做对比，给办公室囤货人群。");
        hot("小户型收纳：不打孔的墙面方案", "XHS", "HOME",
                "聚焦租房人群，展示免打孔收纳的承重与取用动线。");
        hot("换季护肤：屏障修护的3个误区", "DY", "BEAUTY",
                "用对比实验讲过度清洁、频繁刷酸、叠涂过多三个误区。");
        hot("母婴出行清单：轻装但不漏项", "XHS", "BABY",
                "按半天、一天、过夜三种时长给分层清单。");
        hot("双十一后复盘：哪些内容值得二次剪辑", null, null,
                "把高互动片段拆成二次传播素材，通用型内容参考。");
    }

    private void hot(String title, String platform, String category, String angle) {
        HotTopic item = new HotTopic();
        item.setTitle(title);
        item.setPlatform(platform);
        item.setCategory(category);
        item.setAngle(angle);
        item.setValidFrom(LocalDate.now().minusDays(10));
        item.setValidTo(LocalDate.now().plusDays(90));
        item.setStatus("ENABLED");
        item.setUpdatedBy(admin.getId());
        item.setCreatedAt(LocalDateTime.now());
        item.setUpdatedAt(LocalDateTime.now());
        hotTopicMapper.insert(item);
    }

    private void seedSampleTopics() {
        if (topicMapper.selectCount(new LambdaQueryWrapper<Topic>().eq(Topic::getSource, "SAMPLE")) > 0) {
            return;
        }
        List<Plan> plans = List.of(
                new Plan("XHS", "APPAREL", "LT1K", 10),
                new Plan("XHS", "APPAREL", "T1K_10K", 9),
                new Plan("XHS", "APPAREL", "T10K_100K", 7),
                new Plan("XHS", "APPAREL", "GT100K", 6),
                new Plan("XHS", "FOOD", "LT1K", 8),
                new Plan("XHS", "FOOD", "T1K_10K", 8),
                new Plan("XHS", "FOOD", "T10K_100K", 8),
                new Plan("XHS", "FOOD", "GT100K", 8),
                new Plan("DY", "APPAREL", "LT1K", 9),
                new Plan("DY", "APPAREL", "T1K_10K", 7),
                new Plan("DY", "APPAREL", "T10K_100K", 8),
                new Plan("DY", "APPAREL", "GT100K", 8),
                new Plan("XHS", "BEAUTY", "LT1K", 2),
                new Plan("XHS", "BEAUTY", "T1K_10K", 2),
                new Plan("XHS", "BEAUTY", "T10K_100K", 2),
                new Plan("XHS", "BEAUTY", "GT100K", 2),
                new Plan("WX", "APPAREL", "LT1K", 4),
                new Plan("WX", "APPAREL", "T1K_10K", 4),
                new Plan("XHS", "HOME", "LT1K", 4)
        );
        int global = 0;
        for (int p = 0; p < plans.size(); p++) {
            Plan plan = plans.get(p);
            int[] eValues = new int[plan.count];
            for (int i = 0; i < plan.count; i++) {
                eValues[i] = randomE(plan.tier);
            }
            if ("XHS".equals(plan.platform) && "FOOD".equals(plan.category)
                    && "T1K_10K".equals(plan.tier) && plan.count >= 5) {
                // 留一组并列，演示平均名次
                eValues[3] = eValues[4];
            }
            for (int i = 0; i < plan.count; i++) {
                Topic topic = new Topic();
                topic.setTitle(titleOf(plan, global++));
                topic.setSource("SAMPLE");
                topic.setOwnerUserId(null);
                topic.setPlatform(plan.platform);
                topic.setCategory(plan.category);
                topic.setFollowerTier(plan.tier);
                topic.setScene(sceneOf(global));
                topic.setHook(hookOf(global));
                topic.setSellingPoint(sellingPointOf(plan.category, global));
                topic.setPublishDate(LocalDate.now().minusDays(25 + random.nextInt(35)));
                topic.setAccountRef("SAMPLE-" + plan.platform + "-" + plan.category + "-" + p + "-" + i);
                topic.setCollectDate(topic.getPublishDate().plusDays(7));
                topic.setStatus("ACTIVE");
                topic.setCreatedBy(admin.getId());
                topic.setCreatedAt(LocalDateTime.now());
                topic.setUpdatedAt(LocalDateTime.now());
                topic.setDeleted(0);
                topic.setCode(topicService.nextCode(plan.platform));
                topicMapper.insert(topic);
                insertCompleteEngagement(topic, admin.getId(), eValues[i]);
            }
        }
    }

    private void seedSelfTopics() {
        if (topicMapper.selectCount(new LambdaQueryWrapper<Topic>()
                .eq(Topic::getSource, "SELF").eq(Topic::getOwnerUserId, merchant.getId())) > 0) {
            return;
        }
        String[][] complete = {
                {"夏季通勤连衣裙实测：显瘦但不闷", "APPAREL", "T1K_10K", "垂感面料、通勤不皱、微胖显瘦"},
                {"小个子风衣避坑：长度和肩线最关键", "APPAREL", "LT1K", "肩线利落、长度显高、通勤百搭"},
                {"办公室囤货：低糖酸奶配料表对比", "FOOD", "T1K_10K", "低糖配方、配料干净、口感浓稠"},
                {"换季面霜怎么选：三类肤质分别说", "BEAUTY", "LT1K", "修护屏障、不搓泥、秋冬保湿"},
                {"周末咖啡馆探店：出片机位和点单", "FOOD", "T10K_100K", "氛围感、出片机位、人均50"}
        };
        for (int i = 0; i < complete.length; i++) {
            Topic topic = selfTopic(complete[i][0], "XHS", complete[i][1],
                    complete[i][2], complete[i][3], LocalDate.now().minusDays(25 + i * 3));
            topicMapper.insert(topic);
            insertCompleteEngagement(topic, merchant.getId(), randomE(complete[i][2]));
        }
        // 待回流：发布已满 7 天，尚未登记
        String[][] pending = {
                {"秋季针织开衫：三套通勤搭配", "XHS", "APPAREL", "LT1K", "亲肤针织、不起球、叠穿不臃肿"},
                {"低糖饼干办公室试吃：甜度够不够", "DY", "FOOD", "T1K_10K", "低糖配方、独立小包、口感酥脆"},
                {"小户型桌面收纳：一周整理记录", "XHS", "HOME", "LT1K", "免打孔、分区收纳、取用顺手"},
                {"通勤防晒实测：会不会搓泥", "DY", "BEAUTY", "T1K_10K", "SPF50+、成膜快、不假白"}
        };
        for (int i = 0; i < pending.length; i++) {
            Topic topic = selfTopic(pending[i][0], pending[i][1], pending[i][2], pending[i][3],
                    pending[i][4], LocalDate.now().minusDays(9 + i));
            topicMapper.insert(topic);
        }
        // 部分缺失
        Topic partial = selfTopic("连衣裙洗后变形吗：两周跟踪", "XHS", "APPAREL", "LT1K",
                "垂感面料、通勤不皱", LocalDate.now().minusDays(18));
        topicMapper.insert(partial);
        Engagement engagement = new Engagement();
        engagement.setTopicId(partial.getId());
        engagement.setDayOffset(7);
        engagement.setCollectedOn(partial.getPublishDate().plusDays(7));
        engagement.setLikes(180);
        engagement.setCollects(42);
        engagement.setComments(null);
        engagement.setState("PARTIAL");
        engagement.setMissingFields("comments");
        engagement.setRecordedBy(merchant.getId());
        engagement.setCreatedAt(LocalDateTime.now());
        engagement.setUpdatedAt(LocalDateTime.now());
        engagementMapper.insert(engagement);

        // 归档
        Topic archived = selfTopic("已归档：去年的爆款复盘", "XHS", "APPAREL", "T1K_10K",
                "高互动开头、评论区维护", LocalDate.now().minusDays(60));
        archived.setStatus("ARCHIVED");
        topicMapper.insert(archived);
        insertCompleteEngagement(archived, merchant.getId(), 980);
    }

    private Topic selfTopic(String title, String platform, String category, String tier,
                            String sellingPoint, LocalDate publishDate) {
        Topic topic = new Topic();
        topic.setTitle(title);
        topic.setSource("SELF");
        topic.setOwnerUserId(merchant.getId());
        topic.setPlatform(platform);
        topic.setCategory(category);
        topic.setFollowerTier(tier);
        topic.setScene(sceneOf(title.length()));
        topic.setHook(hookOf(title.length()));
        topic.setSellingPoint(sellingPoint);
        topic.setPublishDate(publishDate);
        topic.setShootPlan("按周计划拍摄，发布前检查封面与前三秒");
        topic.setMemo("演示用自建选题");
        topic.setStatus("ACTIVE");
        topic.setCreatedBy(merchant.getId());
        topic.setCreatedAt(LocalDateTime.now());
        topic.setUpdatedAt(LocalDateTime.now());
        topic.setDeleted(0);
        topic.setCode(topicService.nextCode(platform));
        return topic;
    }

    private void insertCompleteEngagement(Topic topic, Long userId, int e) {
        int likes = Math.max(1, (int) Math.round(e * 0.62));
        int collects = Math.max(0, (int) Math.round(e * 0.26));
        int comments = Math.max(0, e - likes - collects);
        Engagement engagement = new Engagement();
        engagement.setTopicId(topic.getId());
        engagement.setDayOffset(7);
        engagement.setCollectedOn(topic.getPublishDate().plusDays(7));
        engagement.setLikes(likes);
        engagement.setCollects(collects);
        engagement.setComments(comments);
        engagement.setState("COMPLETE");
        engagement.setMissingFields("");
        engagement.setRecordedBy(userId);
        engagement.setCreatedAt(LocalDateTime.now());
        engagement.setUpdatedAt(LocalDateTime.now());
        engagementMapper.insert(engagement);
    }

    private int randomE(String tier) {
        return switch (tier) {
            case "LT1K" -> 80 + random.nextInt(570);
            case "T1K_10K" -> 250 + random.nextInt(1350);
            case "T10K_100K" -> 900 + random.nextInt(4100);
            default -> 2500 + random.nextInt(9500);
        };
    }

    private String titleOf(Plan plan, int serial) {
        String[] subjects = switch (plan.category) {
            case "FOOD" -> new String[]{"低糖酸奶", "挂耳咖啡", "全麦面包", "即食鸡胸",
                    "冻干水果", "气泡水", "坚果礼盒", "速食意面"};
            case "BEAUTY" -> new String[]{"保湿精华", "修护面霜", "通勤防晒", "持妆粉底液",
                    "卸妆膏", "豆沙口红", "控油洗发水", "身体乳"};
            case "HOME" -> new String[]{"收纳盒", "香薰蜡烛", "厨房置物架", "床品四件套",
                    "落地灯", "桌面风扇", "地毯", "洗衣凝珠"};
            default -> new String[]{"通勤衬衫", "小个子风衣", "直筒牛仔裤", "针织开衫",
                    "运动套装", "真丝半裙", "防晒外套", "基础白T"};
        };
        String[] angles = switch (plan.category) {
            case "FOOD" -> new String[]{"配料表我逐项读了", "连吃一周的真实感受", "办公室囤货清单",
                    "同价位谁更值得买", "减脂期能不能吃", "口感测评不吹不黑",
                    "复购三次才敢推荐", "早餐三分钟搞定", "避坑：别被包装骗了",
                    "热量和饱腹感对比", "配料干净的标准", "囤一箱会不会吃腻"};
            case "BEAUTY" -> new String[]{"成分表我逐项读了", "空瓶两瓶才敢推荐", "通勤包里的常驻",
                    "同价位对比差别在这里", "敏感肌能不能用", "质地和吸收速度实测",
                    "复购三次的 reasons", "早八三分钟出门", "避坑：别只看宣传",
                    "妆前妆后对比", "屏障修护的关键", "夏天用会不会闷"};
            case "HOME" -> new String[]{"租房也能用", "小户型实测", "收纳前后对比",
                    "同价位谁更稳", "承重和取用动线", "用了一个月的感受",
                    "不占台面的方案", "打扫方不方便", "避坑：别只看颜值",
                    "三个场景分别说", "细节决定好不好用", "复购清单"};
            default -> new String[]{"怎么选？我把细节拆给你看", "实测两周后只说真实感受", "这3个细节最容易被忽略",
                    "同价位对比差别在这里", "搭配公式可以直接抄", "显瘦的关键不是版型",
                    "洗了五次还像新的吗", "通勤和周末都能穿", "避坑指南别只看面料",
                    "缺点我也写出来了", "小个子也能穿出比例", "一件顶三件的搭法"};
        };
        String appendix = "XHS".equals(plan.platform) ? "小红书实测" : "DY".equals(plan.platform) ? "抖音实测" : "视频号实测";
        return subjects[serial % subjects.length] + "：" + angles[(serial * 5 + serial / 8) % angles.length]
                + "｜" + appendix;
    }

    private String sellingPointOf(String category, int index) {
        String[] points = switch (category) {
            case "FOOD" -> new String[]{"低糖配方、口感浓稠、配料干净", "中度烘焙、坚果香、冷萃也顺口",
                    "全麦粉占比高、无蔗糖、饱腹感强", "高蛋白低脂、开袋即食、不柴",
                    "冻干锁鲜、无添加糖、酸甜适中", "0糖0脂、气泡细腻、解腻",
                    "每日坚果、独立小包、新鲜不哈喇", "低脂意面、酱包浓郁、五分钟出锅"};
            case "BEAUTY" -> new String[]{"补水保湿、质地清爽、敏感肌可用", "修护屏障、不搓泥、秋冬保湿",
                    "SPF50+、成膜快、不假白", "持妆12小时、遮瑕自然、不卡粉",
                    "乳化快、不糊眼、卸得干净", "低饱和豆沙、黄皮显白、不拔干",
                    "控油蓬松、无硅油、留香淡", "烟酰胺提亮、吸收快、不黏腻"};
            case "HOME" -> new String[]{"免打孔、承重稳、租房友好", "小户型、可折叠、不占空间",
                    "分区收纳、取用顺手、易清洁", "原木色、百搭、质感自然",
                    "静音、三档调节、省电", "可水洗、不掉毛、防滑",
                    "暖光、氛围感、定时", "清洁力强、留香淡、不伤手"};
            default -> new String[]{"垂感面料、通勤不皱、微胖显瘦", "免烫抗皱、肩线利落、小个子友好",
                    "直筒版型、遮胯显腿直、四季百搭", "亲肤针织、不起球、叠穿不臃肿",
                    "高腰设计、收腹提臀、弹力舒适", "真丝质感、轻盈透气、光泽自然",
                    "防晒指数UPF50+、冰感面料、轻便", "纯棉透气、领口不易变形、基础百搭"};
        };
        return points[index % points.length];
    }

    private String sceneOf(int seed) {
        String[] scenes = {"REVIEW", "TUTORIAL", "SCENARIO", "STORY", "UNBOXING", "LIST", "OTHER"};
        return scenes[Math.abs(seed) % scenes.length];
    }

    private String hookOf(int seed) {
        String[] hooks = {"QUESTION", "CONTRAST", "PAIN_POINT", "BENEFIT", "SUSPENSE", "COMPARISON", "OTHER"};
        return hooks[Math.abs(seed * 3 + 1) % hooks.length];
    }

    private void seedOperationLogs() {
        if (operationLogMapper.selectCount(null) > 0) {
            return;
        }
        logRow(admin.getId(), "admin", "SYSTEM_INIT", "SYSTEM", null,
                "初始化演示数据：公开样本与词表");
        logRow(admin.getId(), "admin", "SCORE_RECOMPUTE", "SYSTEM", null,
                "初始化效果指数批次");
        logRow(merchant.getId(), "merchant", "LOGIN", "USER", String.valueOf(merchant.getId()),
                "演示账号登录");
    }

    private void logRow(Long userId, String username, String action, String targetType,
                        String targetId, String summary) {
        OperationLog log = new OperationLog();
        log.setUserId(userId);
        log.setUsername(username);
        log.setAction(action);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setSummary(summary);
        log.setIp("127.0.0.1");
        log.setCreatedAt(LocalDateTime.now().minusMinutes(5));
        operationLogMapper.insert(log);
    }

    private record Plan(String platform, String category, String tier, int count) {
    }
}
