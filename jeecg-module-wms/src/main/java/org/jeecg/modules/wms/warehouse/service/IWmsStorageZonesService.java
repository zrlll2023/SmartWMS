package org.jeecg.modules.wms.warehouse.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.jeecg.modules.wms.warehouse.entity.WmsStorageZones;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * @Description: 储区表
 * @Author: jeecg-boot
 * @Date:   2026-09-06
 * @Version: V1.0
 */
public interface IWmsStorageZonesService extends IService<WmsStorageZones> {

    // 分页查询储区表
    IPage<WmsStorageZones> queryList(WmsStorageZones wmsStorageZones, Integer pageNo, Integer pageSize);

    /**
     * 新增储区（校验所属仓库存在与储区编码唯一性，默认状态初始化为“创建”）
     *
     * @param wmsStorageZones 储区信息
     */
    void add(WmsStorageZones wmsStorageZones);

    /**
     * 编辑储区（校验储区存在、所属仓库有效及储区编码唯一性）
     *
     * @param wmsStorageZones 储区信息
     */
    void edit(WmsStorageZones wmsStorageZones);

    /**
     * 删除储区（仅“创建”状态允许删除）
     *
     * @param id 储区ID
     */
    void delete(String id);

    /**
     * 批量删除储区（仅“创建”状态允许删除）
     *
     * @param ids 储区ID集合
     */
    void deleteBatch(List<String> ids);

    /**
     * 启用储区（仅“创建”或“禁用”状态可启用，且所属仓库必须已启用）
     *
     * @param id 储区ID
     */
    void enable(String id);

    /**
     * 禁用储区（仅“启用”状态可禁用）
     *
     * @param id 储区ID
     */
    void disable(String id);
}
