package org.jeecg.modules.wms.warehouse.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.warehouse.entity.WmsStorageLocations;
import org.jeecg.modules.wms.warehouse.vo.LocationBarcodePrintVO;

import java.util.List;

/**
 * @Description: 储位表
 * @Author: jeecg-boot
 * @Date:   2026-09-06
 * @Version: V1.0
 */
public interface IWmsStorageLocationsService extends IService<WmsStorageLocations> {

    /**
     * 分页联表查询储位列表（回显所属仓库名称与所属储区名称）
     *
     * @param wmsStorageLocations 查询条件
     * @param pageNo              当前页码
     * @param pageSize            每页条数
     * @return 分页结果
     */
    IPage<WmsStorageLocations> queryList(WmsStorageLocations wmsStorageLocations, Integer pageNo, Integer pageSize);

    /**
     * 新增储位（校验必填、仓库与储区归属、编码唯一性，默认状态为创建）
     *
     * @param wmsStorageLocations 储位信息
     */
    void add(WmsStorageLocations wmsStorageLocations);

    /**
     * 编辑储位（启用状态下锁定核心字段，非启用状态校验编码唯一性与归属关系）
     *
     * @param wmsStorageLocations 储位信息
     */
    void edit(WmsStorageLocations wmsStorageLocations);

    /**
     * 删除储位（仅“创建”状态允许删除）
     *
     * @param id 储位ID
     */
    void delete(String id);

    /**
     * 批量删除储位（仅“创建”状态允许删除）
     *
     * @param ids 储位ID集合
     */
    void deleteBatch(List<String> ids);

    /**
     * 启用储位（仅“创建”或“禁用”状态可启用，且所属仓库与储区必须已启用）
     *
     * @param id 储位ID
     */
    void enable(String id);

    /**
     * 禁用储位（仅“启用”状态可禁用）
     *
     * @param id 储位ID
     */
    void disable(String id);

    /**
     * 获取储位条码打印数据列表（支持按勾选ID集合或按查询条件全量打印，生成 Code 128B Base64 条码）
     *
     * @param wmsStorageLocations 查询条件（未传 ids 时生效）
     * @param ids                 勾选的储位ID（逗号分隔，优先级高于查询条件）
     * @return 储位条码打印视图列表
     */
    List<LocationBarcodePrintVO> printBarcode(WmsStorageLocations wmsStorageLocations, String ids);

}
