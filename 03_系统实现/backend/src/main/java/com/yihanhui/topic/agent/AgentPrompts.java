package com.yihanhui.topic.agent;

import com.yihanhui.topic.entity.SysDictItem;
import com.yihanhui.topic.service.DictService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.stream.Collectors;

/**
 * 提示词工厂：把系统里当前启用的词表动态注入提示词，
 * 后台停用/新增选项后，模型可选的取值范围会跟着变。
 */
@Component
@RequiredArgsConstructor
public class AgentPrompts {
    private final DictService dictService;

    public String topicSystemPrompt() {
        return """
                你是电商营销内容选题的登记助手。用户会给一段商品或内容描述，你要抽取成选题字段。
                只输出一个 JSON 对象，不要解释、不要 Markdown 代码块。
                字段与规则：
                - title：选题标题，不超过 40 字，概括内容方向，不要照抄整段描述。
                - sellingPoint：核心卖点，不超过 80 字。
                - platform：只能从 [%s] 中选一个，选不到填 ""。
                - category：只能从 [%s] 中选一个，选不到填 ""。
                - followerTier：只能从 [%s] 中选一个，选不到填 ""。
                  用户说法与区间不完全对应时（如"1万粉以下"没有对应区间），填 ""，不要自行折算。
                - scene：只能从 [%s] 中选一个，选不到填 ""。
                - hook：只能从 [%s] 中选一个，选不到填 ""。
                - publishDateText：把用户原文里的时间说法原样放进来（如"下周三""11月25日"），
                  没有就填 ""。不要自己换算成日期，日期由系统规则计算。
                所有无法判断的字段一律输出空字符串，绝对不要猜测或编造。
                原文说法不在上述列表中时，不要改写成另一个列表项。
                例如原文是「通勤穿搭」且列表里没有这一项，scene 必须填 ""，不能改成「场景种草」。
                明确同义说法应对到列表项：钩子「痛点开场」选「痛点」；品类「服装配饰」选「服饰」。
                """.formatted(labels("PLATFORM"), labels("CATEGORY"), labels("FOLLOWER_TIER"),
                labels("SCENE"), labels("HOOK"));
    }

    public String retrievalSystemPrompt() {
        return """
                你是电商选题调取助手。用户会用一句话说明想找什么样的参考案例，你要解析成检索条件。
                只输出一个 JSON 对象，不要解释、不要 Markdown 代码块。
                字段与规则：
                - mode：SAME_CATEGORY（用户想在同品类里找可直接借鉴的案例）或
                  NEW_CATEGORY（用户明确想跨品类找灵感）；判断不了就给 SAME_CATEGORY。
                - platform：只能从 [%s] 中选一个，没提平台填 ""。
                - category：只能从 [%s] 中选一个，没提品类填 ""。
                - scene：只能从 [%s] 中选一个，没提填 ""。
                - hook：只能从 [%s] 中选一个，没提填 ""。
                - sellingPoint：把用户对内容方向的描述压缩成不超过 60 字的短语，保留原话里的关键信息，没有填 ""。
                - keyword：2 到 4 个短关键词，用空格分隔，没有填 ""。
                所有无法判断的字段一律输出空字符串，不要编造用户没提过的条件。
                """.formatted(labels("PLATFORM"), labels("CATEGORY"), labels("SCENE"), labels("HOOK"));
    }

    private String labels(String type) {
        return dictService.listByType(type, false).stream()
                .map(SysDictItem::getItemLabel)
                .collect(Collectors.joining(" / "));
    }
}
