package org.jeecg.modules.wms.warehouse.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.PageDTO;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import org.jeecg.common.exception.JeecgBootException;
import org.jeecg.common.util.oConvertUtils;
import org.jeecg.modules.wms.config.WarehouseDictEnum;
import org.jeecg.modules.wms.warehouse.entity.WmsStorageZones;
import org.jeecg.modules.wms.warehouse.entity.WmsWarehouses;
import org.jeecg.modules.wms.warehouse.mapper.WmsStorageZonesMapper;
import org.jeecg.modules.wms.warehouse.service.IWmsStorageZonesService;
import org.jeecg.modules.wms.warehouse.service.IWmsWarehousesService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;

import java.util.List;

/**
 * @Description: 储区表
 * @Author: jeecg-boot
 * @Date:   2026-09-06
 * @Version: V1.0
 */
@Service
public class WmsStorageZonesServiceImpl extends ServiceImpl<WmsStorageZonesMapper, WmsStorageZones> implements IWmsStorageZonesService {

    @Autowired
    private IWmsWarehousesService wmsWarehousesService;

    @Override
    public IPage<WmsStorageZones> queryList(WmsStorageZones wmsStorageZones, Integer pageNo, Integer pageSize) {

        // 向 threadLocal 中设置分页参数
        Page<WmsStorageZones> objects = PageHelper.startPage(pageNo, pageSize);
        // 当执行 mapper 时被 pageInterceptor 拦截器拦截，向原始sql后拼接 limit ?,?
        List<WmsStorageZones> wmsStorageZones1 = getBaseMapper().queryList(wmsStorageZones);

        PageDTO<WmsStorageZones> wmsStorageZonesPageDTO = new PageDTO<>();
        wmsStorageZonesPageDTO.setRecords(wmsStorageZones1); // 当前页的数据
        wmsStorageZonesPageDTO.setTotal(objects.getTotal()); // 总记录数
        wmsStorageZonesPageDTO.setPages(objects.getPages()); // 总页数
        wmsStorageZonesPageDTO.setCurrent(pageNo); // 当前页码
        wmsStorageZonesPageDTO.setSize(pageSize); // 每页记录数

        return wmsStorageZonesPageDTO;
    }

    /**
     * 新增储区
     * 实现步骤：校验所属仓库与储区编码非空 -> 校验所属仓库存在 -> 去除编码首尾空白并校验唯一性 -> 状态初始化为“创建”后入库
     */
    @Override
    public void add(WmsStorageZones wmsStorageZones) {
        if (oConvertUtils.isEmpty(wmsStorageZones.getWarehouseId())) {
            throw new JeecgBootException("所属仓库不能为空");
        }
        validateWarehouseExists(wmsStorageZones.getWarehouseId());

        if (oConvertUtils.isEmpty(wmsStorageZones.getZoneCode())) {
            throw new JeecgBootException("储区编码不能为空");
        }
        String zoneCode = wmsStorageZones.getZoneCode().trim();
        wmsStorageZones.setZoneCode(zoneCode);
        validateZoneCodeUnique(zoneCode, null);

        // 新增储区状态默认为“创建”
        wmsStorageZones.setStatus(WarehouseDictEnum.STATUS_CREATED.getCode());
        this.save(wmsStorageZones);
    }

    /**
     * 编辑储区
     * 实现步骤：校验储区ID非空及记录存在 -> 按需校验所属仓库存在 -> 去除编码首尾空白并校验全局唯一性（排除自身） -> 更新入库
     */
    @Override
    public void edit(WmsStorageZones wmsStorageZones) {
        if (oConvertUtils.isEmpty(wmsStorageZones.getId())) {
            throw new JeecgBootException("储区ID不能为空");
        }
        getByIdOrThrow(wmsStorageZones.getId());

        if (oConvertUtils.isNotEmpty(wmsStorageZones.getWarehouseId())) {
            validateWarehouseExists(wmsStorageZones.getWarehouseId());
        }
        if (oConvertUtils.isNotEmpty(wmsStorageZones.getZoneCode())) {
            String zoneCode = wmsStorageZones.getZoneCode().trim();
            wmsStorageZones.setZoneCode(zoneCode);
            validateZoneCodeUnique(zoneCode, wmsStorageZones.getId());
        }
        this.updateById(wmsStorageZones);
    }

    /**
     * 删除单个储区
     * 实现步骤：校验储区存在 -> 校验当前状态必须为“创建” -> 执行删除
     */
    @Override
    public void delete(String id) {
        WmsStorageZones zone = getByIdOrThrow(id);
        if (!WarehouseDictEnum.STATUS_CREATED.getCode().equals(zone.getStatus())) {
            throw new JeecgBootException("仅“创建”状态的储区允许删除");
        }
        this.removeById(id);
    }

    /**
     * 批量删除储区
     * 实现步骤：空集合卫语句返回 -> 批量查询并校验所有储区均为“创建”状态 -> 统一批量删除
     */
    @Override
    public void deleteBatch(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        List<WmsStorageZones> zones = this.listByIds(ids);
        for (WmsStorageZones zone : zones) {
            if (!WarehouseDictEnum.STATUS_CREATED.getCode().equals(zone.getStatus())) {
                throw new JeecgBootException("仅“创建”状态的储区允许删除");
            }
        }
        this.removeByIds(ids);
    }

    /**
     * 启用储区
     * 实现步骤：校验储区存在且处于“创建”或“禁用”状态 -> 校验所属仓库存在且已启用 -> 更新状态为“启用”
     */
    @Override
    public void enable(String id) {
        WmsStorageZones zone = getByIdOrThrow(id);
        String status = zone.getStatus();
        // 储区状态为“创建”或“禁用”时方可启用
        if (!(WarehouseDictEnum.STATUS_CREATED.getCode().equals(status)
                || WarehouseDictEnum.STATUS_INACTIVE.getCode().equals(status))) {
            throw new JeecgBootException("储区状态为“创建”或“禁用”时方可启用");
        }
        // 校验所属仓库必须存在且已启用
        WmsWarehouses warehouse = validateWarehouseExists(zone.getWarehouseId());
        if (!WarehouseDictEnum.STATUS_ACTIVE.getCode().equals(warehouse.getStatus())) {
            throw new JeecgBootException("所属仓库未启用，无法启用该储区");
        }
        zone.setStatus(WarehouseDictEnum.STATUS_ACTIVE.getCode());
        this.updateById(zone);
    }

    /**
     * 禁用储区
     * 实现步骤：校验储区存在且处于“启用”状态 -> 更新状态为“禁用”
     */
    @Override
    public void disable(String id) {
        WmsStorageZones zone = getByIdOrThrow(id);
        // 储区状态为“启用”时方可禁用
        if (!WarehouseDictEnum.STATUS_ACTIVE.getCode().equals(zone.getStatus())) {
            throw new JeecgBootException("储区状态为“启用”时方可禁用");
        }
        zone.setStatus(WarehouseDictEnum.STATUS_INACTIVE.getCode());
        this.updateById(zone);
    }

    /**
     * 按ID查询储区，不存在则抛出业务异常
     */
    private WmsStorageZones getByIdOrThrow(String id) {
        WmsStorageZones zone = this.getById(id);
        if (zone == null) {
            throw new JeecgBootException("储区不存在");
        }
        return zone;
    }

    /**
     * 校验所属仓库存在并返回仓库实体
     */
    private WmsWarehouses validateWarehouseExists(String warehouseId) {
        WmsWarehouses warehouse = wmsWarehousesService.getById(warehouseId);
        if (warehouse == null) {
            throw new JeecgBootException("所属仓库不存在");
        }
        return warehouse;
    }

    /**
     * 校验储区编码全局唯一（编辑时排除自身ID）
     */
    private void validateZoneCodeUnique(String zoneCode, String excludeId) {
        LambdaQueryWrapper<WmsStorageZones> wrapper = new LambdaQueryWrapper<WmsStorageZones>()
                .eq(WmsStorageZones::getZoneCode, zoneCode);
        if (oConvertUtils.isNotEmpty(excludeId)) {
            wrapper.ne(WmsStorageZones::getId, excludeId);
        }
        if (this.count(wrapper) > 0) {
            throw new JeecgBootException("储区编码已经存在");
        }
    }
}
