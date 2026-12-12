package org.jeecg.modules.wms.warehouse.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;

/**
 * 储位条码打印视图对象
 * 职责：封装单个储位标签打印所需的基础信息与 Code 128B 条码图片 Base64 数据。
 *
 * @Author: zrl
 * @Date: 2026-12-13
 * @Version: 2.0
 */
@Data
@Accessors(chain = true)
@Schema(description = "储位条码打印视图对象")
public class LocationBarcodePrintVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 储位主键ID */
    @Schema(description = "储位主键ID")
    private String id;

    /** 储位编码（条码明文内容） */
    @Schema(description = "储位编码")
    private String locationCode;

    /** 所属仓库名称 */
    @Schema(description = "所属仓库名称")
    private String warehouseName;

    /** 所属储区名称 */
    @Schema(description = "所属储区名称")
    private String zoneName;

    /** Code 128B 条码图片 Base64（data:image/png;base64,...） */
    @Schema(description = "Code 128B 条码图片 Base64")
    private String barcodeBase64;
}
