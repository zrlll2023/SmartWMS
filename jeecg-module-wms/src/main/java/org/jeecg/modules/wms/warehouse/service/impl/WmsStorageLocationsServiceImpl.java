package org.jeecg.modules.wms.warehouse.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.PageDTO;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import org.jeecg.common.exception.JeecgBootException;
import org.jeecg.common.util.oConvertUtils;
import org.jeecg.modules.wms.config.WarehouseDictEnum;
import org.jeecg.modules.wms.util.BarcodeUtil;
import org.jeecg.modules.wms.warehouse.entity.WmsStorageLocations;
import org.jeecg.modules.wms.warehouse.entity.WmsStorageZones;
import org.jeecg.modules.wms.warehouse.entity.WmsWarehouses;
import org.jeecg.modules.wms.warehouse.mapper.WmsStorageLocationsMapper;
import org.jeecg.modules.wms.warehouse.service.IWmsStorageLocationsService;
import org.jeecg.modules.wms.warehouse.service.IWmsStorageZonesService;
import org.jeecg.modules.wms.warehouse.service.IWmsWarehousesService;
import org.jeecg.modules.wms.warehouse.vo.LocationBarcodePrintVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * @Description: 储位表业务实现（含联表分页、增删改校验、启用/禁用状态流转与条码打印）
 * @Author: jeecg-boot
 * @Date:   2026-09-06
 * @Version: V1.0
 */
@Service
public class WmsStorageLocationsServiceImpl extends ServiceImpl<WmsStorageLocationsMapper, WmsStorageLocations> implements IWmsStorageLocationsService {

    /** 单次批量打印储位条码的最大条数限制，防止无条件全表打印导致内存溢出 */
    private static final int MAX_BARCODE_PRINT_COUNT = 500;

    @Autowired
    private IWmsWarehousesService wmsWarehousesService;

    @Autowired
    private IWmsStorageZonesService wmsStorageZonesService;

    /**
     * 分页联表查询储位列表
     * 通过 PageHelper 拦截自定义联表 SQL，回显所属仓库名称与所属储区名称，并封装为 MyBatis-Plus PageDTO 返回
     */
    @Override
    public IPage<WmsStorageLocations> queryList(WmsStorageLocations wmsStorageLocations, Integer pageNo, Integer pageSize) {
        Page<WmsStorageLocations> page = PageHelper.startPage(pageNo, pageSize);
        List<WmsStorageLocations> records = getBaseMapper().queryList(wmsStorageLocations);

        PageDTO<WmsStorageLocations> pageDTO = new PageDTO<>();
        pageDTO.setRecords(records);
        pageDTO.setTotal(page.getTotal());
        pageDTO.setPages(page.getPages());
        pageDTO.setCurrent(pageNo);
        pageDTO.setSize(pageSize);
        return pageDTO;
    }

    /**
     * 新增储位
     * 实现步骤：校验必填字段 -> 去除储位编码首尾空白 -> 校验仓库与储区存在及归属关系 -> 校验储位编码唯一性 -> 初始化状态为“创建”并入库
     */
    @Override
    public void add(WmsStorageLocations wmsStorageLocations) {
        validateRequiredFieldsOnAdd(wmsStorageLocations);

        String locationCode = wmsStorageLocations.getLocationCode().trim();
        wmsStorageLocations.setLocationCode(locationCode);

        validateWarehouseAndZone(wmsStorageLocations.getWarehouseId(), wmsStorageLocations.getZoneId());
        validateLocationCodeUnique(locationCode, null);

        // 新增储位状态强制初始化为“创建”
        wmsStorageLocations.setStatus(WarehouseDictEnum.STATUS_CREATED.getCode());
        this.save(wmsStorageLocations);
    }

    /**
     * 编辑储位
     * 实现步骤：校验记录存在 -> 若当前为“启用”状态则锁定 6 个核心字段仅允许修改辅助/物理属性；
     * 若为非“启用”状态则禁止直接改状态，并按需重新校验仓库/储区归属关系及储位编码唯一性
     */
    @Override
    public void edit(WmsStorageLocations wmsStorageLocations) {
        if (oConvertUtils.isEmpty(wmsStorageLocations.getId())) {
            throw new JeecgBootException("储位ID不能为空");
        }
        WmsStorageLocations existing = getByIdOrThrow(wmsStorageLocations.getId());

        if (oConvertUtils.isNotEmpty(wmsStorageLocations.getLocationCode())) {
            wmsStorageLocations.setLocationCode(wmsStorageLocations.getLocationCode().trim());
        }

        // 启用状态下锁定核心字段，仅允许修改物理/辅助属性
        if (WarehouseDictEnum.STATUS_ACTIVE.getCode().equals(existing.getStatus())) {
            validateImmutableFieldsWhenActive(existing, wmsStorageLocations);
            this.updateById(wmsStorageLocations);
            return;
        }

        // 非启用状态禁止通过编辑接口直接修改状态
        if (oConvertUtils.isNotEmpty(wmsStorageLocations.getStatus())
                && !Objects.equals(existing.getStatus(), wmsStorageLocations.getStatus())) {
            throw new JeecgBootException("请通过启用/禁用接口变更储位状态");
        }

        // 若变更了所属仓库或所属储区，需重新校验归属关系
        if (oConvertUtils.isNotEmpty(wmsStorageLocations.getWarehouseId())
                || oConvertUtils.isNotEmpty(wmsStorageLocations.getZoneId())) {
            String targetWarehouseId = oConvertUtils.isNotEmpty(wmsStorageLocations.getWarehouseId())
                    ? wmsStorageLocations.getWarehouseId()
                    : existing.getWarehouseId();
            String targetZoneId = oConvertUtils.isNotEmpty(wmsStorageLocations.getZoneId())
                    ? wmsStorageLocations.getZoneId()
                    : existing.getZoneId();
            validateWarehouseAndZone(targetWarehouseId, targetZoneId);
        }

        if (oConvertUtils.isNotEmpty(wmsStorageLocations.getLocationCode())) {
            validateLocationCodeUnique(wmsStorageLocations.getLocationCode(), wmsStorageLocations.getId());
        }

        this.updateById(wmsStorageLocations);
    }

    /**
     * 删除单个储位
     * 校验储位存在且当前状态为“创建”，满足条件后执行删除
     */
    @Override
    public void delete(String id) {
        WmsStorageLocations location = getByIdOrThrow(id);
        if (!WarehouseDictEnum.STATUS_CREATED.getCode().equals(location.getStatus())) {
            throw new JeecgBootException("仅“创建”状态的储位允许删除");
        }
        this.removeById(id);
    }

    /**
     * 批量删除储位
     * 校验待删除集合中所有储位状态均为“创建”，全部合法后统一批量删除
     */
    @Override
    public void deleteBatch(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        List<WmsStorageLocations> locations = this.listByIds(ids);
        for (WmsStorageLocations location : locations) {
            if (!WarehouseDictEnum.STATUS_CREATED.getCode().equals(location.getStatus())) {
                throw new JeecgBootException("仅“创建”状态的储位允许删除");
            }
        }
        this.removeByIds(ids);
    }

    /**
     * 启用储位
     * 校验储位存在且处于“创建”或“禁用”状态，同时确认所属仓库与所属储区均已启用，通过后更新状态为“启用”
     */
    @Override
    public void enable(String id) {
        WmsStorageLocations location = getByIdOrThrow(id);
        String status = location.getStatus();

        // 储位状态为“创建”或“禁用”时方可启用
        if (!(WarehouseDictEnum.STATUS_CREATED.getCode().equals(status)
                || WarehouseDictEnum.STATUS_INACTIVE.getCode().equals(status))) {
            throw new JeecgBootException("储位状态为“创建”或“禁用”时方可启用");
        }

        // 校验所属仓库与所属储区均存在且已启用
        validateWarehouseAndZoneActive(location.getWarehouseId(), location.getZoneId());

        location.setStatus(WarehouseDictEnum.STATUS_ACTIVE.getCode());
        this.updateById(location);
    }

    /**
     * 禁用储位
     * 校验储位存在且当前处于“启用”状态，通过后更新状态为“禁用”
     */
    @Override
    public void disable(String id) {
        WmsStorageLocations location = getByIdOrThrow(id);
        // 储位状态为“启用”时方可禁用
        if (!WarehouseDictEnum.STATUS_ACTIVE.getCode().equals(location.getStatus())) {
            throw new JeecgBootException("储位状态为“启用”时方可禁用");
        }
        location.setStatus(WarehouseDictEnum.STATUS_INACTIVE.getCode());
        this.updateById(location);
    }

    /**
     * 获取储位条码打印数据列表
     * 实现步骤：按勾选 ids（优先）或筛选条件查询全部储位 -> 校验结果非空且未超出单次打印上限 ->
     * 逐条校验储位编码并调用 BarcodeUtil 生成 Code 128B Base64 条码 -> 封装打印视图列表返回
     */
    @Override
    public List<LocationBarcodePrintVO> printBarcode(WmsStorageLocations wmsStorageLocations, String ids) {
        List<WmsStorageLocations> locations = resolvePrintLocations(wmsStorageLocations, ids);
        if (locations == null || locations.isEmpty()) {
            throw new JeecgBootException("未查询到可打印的储位数据");
        }
        if (locations.size() > MAX_BARCODE_PRINT_COUNT) {
            throw new JeecgBootException("单次最多打印 " + MAX_BARCODE_PRINT_COUNT + " 个储位条码，请缩小查询范围");
        }
        return locations.stream()
                .map(this::buildBarcodePrintVO)
                .collect(Collectors.toList());
    }

    /**
     * 解析本次需要打印的储位集合
     * 若传入有效的逗号分隔 ids，则按勾选 ID 集合联表查询；否则按传入的筛选条件全量联表查询
     */
    private List<WmsStorageLocations> resolvePrintLocations(WmsStorageLocations query, String ids) {
        if (oConvertUtils.isNotEmpty(ids)) {
            List<String> idList = parseIdList(ids);
            if (idList.isEmpty()) {
                throw new JeecgBootException("请选择需要打印的储位");
            }
            return getBaseMapper().queryListByIds(idList);
        }
        WmsStorageLocations queryCondition = query != null ? query : new WmsStorageLocations();
        return getBaseMapper().queryList(queryCondition);
    }

    /**
     * 将逗号分隔的 ID 字符串拆分为去重且去空白的非空 ID 列表
     */
    private List<String> parseIdList(String ids) {
        if (oConvertUtils.isEmpty(ids)) {
            return Collections.emptyList();
        }
        return Arrays.stream(ids.split(","))
                .map(String::trim)
                .filter(oConvertUtils::isNotEmpty)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * 将单个储位实体转换为条码打印视图对象
     * 校验储位编码非空后生成 Code 128B 条码 Base64 字符串并填充展示字段
     */
    private LocationBarcodePrintVO buildBarcodePrintVO(WmsStorageLocations location) {
        if (oConvertUtils.isEmpty(location.getLocationCode())) {
            throw new JeecgBootException("储位（ID：" + location.getId() + "）缺少储位编码，无法生成条码");
        }
        String locationCode = location.getLocationCode().trim();
        String barcodeBase64 = BarcodeUtil.generateCode128BBase64(locationCode);
        return new LocationBarcodePrintVO()
                .setId(location.getId())
                .setLocationCode(locationCode)
                .setWarehouseName(location.getWarehouseName())
                .setZoneName(location.getZoneName())
                .setBarcodeBase64(barcodeBase64);
    }

    /**
     * 按ID查询储位，不存在则抛出业务异常
     */
    private WmsStorageLocations getByIdOrThrow(String id) {
        WmsStorageLocations location = this.getById(id);
        if (location == null) {
            throw new JeecgBootException("储位不存在");
        }
        return location;
    }

    /**
     * 校验新增储位时的必填字段
     */
    private void validateRequiredFieldsOnAdd(WmsStorageLocations location) {
        if (oConvertUtils.isEmpty(location.getWarehouseId())) {
            throw new JeecgBootException("所属仓库不能为空");
        }
        if (oConvertUtils.isEmpty(location.getZoneId())) {
            throw new JeecgBootException("所属库区不能为空");
        }
        if (oConvertUtils.isEmpty(location.getLocationCode())) {
            throw new JeecgBootException("储位编码不能为空");
        }
        if (oConvertUtils.isEmpty(location.getLocationCategory())) {
            throw new JeecgBootException("储位类别不能为空");
        }
        if (oConvertUtils.isEmpty(location.getLocationType())) {
            throw new JeecgBootException("库位类型不能为空");
        }
        if (oConvertUtils.isEmpty(location.getIsSellable())) {
            throw new JeecgBootException("是否可售不能为空");
        }
    }

    /**
     * 校验所属仓库和所属储区存在，且储区归属于该仓库
     */
    private void validateWarehouseAndZone(String warehouseId, String zoneId) {
        WmsWarehouses warehouse = wmsWarehousesService.getById(warehouseId);
        if (warehouse == null) {
            throw new JeecgBootException("所属仓库不存在");
        }
        WmsStorageZones zone = wmsStorageZonesService.getById(zoneId);
        if (zone == null) {
            throw new JeecgBootException("所属库区不存在");
        }
        if (!Objects.equals(zone.getWarehouseId(), warehouseId)) {
            throw new JeecgBootException("所属库区不属于所选仓库");
        }
    }

    /**
     * 启用储位时校验所属仓库与所属储区均处于启用状态
     */
    private void validateWarehouseAndZoneActive(String warehouseId, String zoneId) {
        WmsWarehouses warehouse = wmsWarehousesService.getById(warehouseId);
        if (warehouse == null) {
            throw new JeecgBootException("所属仓库不存在");
        }
        if (!WarehouseDictEnum.STATUS_ACTIVE.getCode().equals(warehouse.getStatus())) {
            throw new JeecgBootException("所属仓库未启用，无法启用该储位");
        }
        WmsStorageZones zone = wmsStorageZonesService.getById(zoneId);
        if (zone == null) {
            throw new JeecgBootException("所属库区不存在");
        }
        if (!WarehouseDictEnum.STATUS_ACTIVE.getCode().equals(zone.getStatus())) {
            throw new JeecgBootException("所属库区未启用，无法启用该储位");
        }
    }

    /**
     * 校验储位编码全局唯一（编辑时排除自身ID）
     */
    private void validateLocationCodeUnique(String locationCode, String excludeId) {
        LambdaQueryWrapper<WmsStorageLocations> wrapper = new LambdaQueryWrapper<WmsStorageLocations>()
                .eq(WmsStorageLocations::getLocationCode, locationCode);
        if (oConvertUtils.isNotEmpty(excludeId)) {
            wrapper.ne(WmsStorageLocations::getId, excludeId);
        }
        if (this.count(wrapper) > 0) {
            throw new JeecgBootException("储位编码已经存在");
        }
    }

    /**
     * 启用状态下校验 6 个核心字段不允许被修改
     */
    private void validateImmutableFieldsWhenActive(WmsStorageLocations existing, WmsStorageLocations incoming) {
        assertFieldUnchanged(existing.getLocationCode(), incoming.getLocationCode(), "储位编码");
        assertFieldUnchanged(existing.getLocationCategory(), incoming.getLocationCategory(), "储位类别");
        assertFieldUnchanged(existing.getLocationType(), incoming.getLocationType(), "库位类型");
        assertFieldUnchanged(existing.getStatus(), incoming.getStatus(), "状态");
        assertFieldUnchanged(existing.getWarehouseId(), incoming.getWarehouseId(), "所属仓库");
        assertFieldUnchanged(existing.getZoneId(), incoming.getZoneId(), "所属库区");
    }

    /**
     * 校验单个锁定字段是否被修改（传入非空值且与原值不同时抛出业务异常）
     */
    private void assertFieldUnchanged(String originalValue, String incomingValue, String fieldLabel) {
        if (oConvertUtils.isNotEmpty(incomingValue) && !Objects.equals(originalValue, incomingValue)) {
            throw new JeecgBootException("启用的储位不允许修改" + fieldLabel);
        }
    }

}
