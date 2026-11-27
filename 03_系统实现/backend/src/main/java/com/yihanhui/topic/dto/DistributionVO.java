package com.yihanhui.topic.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DistributionVO {
    private Long batchId;
    private String groupKey;
    private String groupDesc;
    private int groupN;
    private int undetermined;
    private List<Bucket> buckets;
    private List<Item> items;

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Bucket {
        private String label;
        private int count;
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Item {
        private Long id;
        private String code;
        private String title;
        private Integer ei;
        private Long rawE;
        private BigDecimal rankR;
        private String state;
        private LocalDate publishDate;
        private boolean mine;
    }
}
