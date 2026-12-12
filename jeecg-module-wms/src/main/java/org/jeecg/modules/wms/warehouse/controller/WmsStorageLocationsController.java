package org.jeecg.modules.wms.warehouse.controller;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.system.query.QueryGenerator;
import org.jeecg.common.system.query.QueryRuleEnum;
import org.jeecg.common.util.oConvertUtils;
import org.jeecg.modules.wms.warehouse.entity.WmsStorageLocations;
import org.jeecg.modules.wms.warehouse.service.IWmsStorageLocationsService;
import org.jeecg.modules.wms.warehouse.vo.LocationBarcodePrintVO;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;

import org.jeecgframework.poi.excel.ExcelImportUtil;
import org.jeecgframework.poi.excel.def.NormalExcelConstants;
import org.jeecgframework.poi.excel.entity.ExportParams;
import org.jeecgframework.poi.excel.entity.ImportParams;
import org.jeecgframework.poi.excel.view.JeecgEntityExcelView;
import org.jeecg.common.system.base.controller.JeecgController;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.servlet.ModelAndView;
import com.alibaba.fastjson.JSON;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.apache.shiro.authz.annotation.RequiresPermissions;

 /**
 * @Description: 储位表
 * @Author: jeecg-boot
 * @Date:   2026-09-06
 * @Version: V1.0
 */
@Tag(name="储位表")
@RestController
@RequestMapping("/warehouse/wmsStorageLocations")
@Slf4j
public class WmsStorageLocationsController extends JeecgController<WmsStorageLocations, IWmsStorageLocationsService> {
	@Autowired
	private IWmsStorageLocationsService wmsStorageLocationsService;
	
	/**
	 * 分页列表查询
	 *
	 * @param wmsStorageLocations
	 * @param pageNo
	 * @param pageSize
	 * @param req
	 * @return
	 */
	//@AutoLog(value = "储位表-分页列表查询")
	@Operation(summary="储位表-分页列表查询")
	@GetMapping(value = "/list")
	public Result<IPage<WmsStorageLocations>> queryPageList(WmsStorageLocations wmsStorageLocations,
								   @RequestParam(name="pageNo", defaultValue="1") Integer pageNo,
								   @RequestParam(name="pageSize", defaultValue="10") Integer pageSize,
								   HttpServletRequest req) {
		IPage<WmsStorageLocations> pageList = wmsStorageLocationsService.queryList(wmsStorageLocations, pageNo, pageSize);
		return Result.OK(pageList);
	}
	
	/**
	 *   添加
	 *
	 * @param wmsStorageLocations
	 * @return
	 */
	@AutoLog(value = "储位表-添加")
	@Operation(summary="储位表-添加")
	@RequiresPermissions("warehouse:wms_storage_locations:add")
	@PostMapping(value = "/add")
	public Result<String> add(@RequestBody WmsStorageLocations wmsStorageLocations) {
		wmsStorageLocationsService.add(wmsStorageLocations);
		return Result.OK("添加成功！");
	}
	
	/**
	 *  编辑
	 *
	 * @param wmsStorageLocations
	 * @return
	 */
	@AutoLog(value = "储位表-编辑")
	@Operation(summary="储位表-编辑")
	@RequiresPermissions("warehouse:wms_storage_locations:edit")
	@RequestMapping(value = "/edit", method = {RequestMethod.PUT,RequestMethod.POST})
	public Result<String> edit(@RequestBody WmsStorageLocations wmsStorageLocations) {
		wmsStorageLocationsService.edit(wmsStorageLocations);
		return Result.OK("编辑成功!");
	}
	
	/**
	 *   通过id删除
	 *
	 * @param id
	 * @return
	 */
	@AutoLog(value = "储位表-通过id删除")
	@Operation(summary="储位表-通过id删除")
	@RequiresPermissions("warehouse:wms_storage_locations:delete")
	@DeleteMapping(value = "/delete")
	public Result<String> delete(@RequestParam(name="id",required=true) String id) {
		wmsStorageLocationsService.delete(id);
		return Result.OK("删除成功!");
	}

	/**
	 * 启用储位
	 *
	 * @param id 储位ID
	 * @return 操作结果
	 */
	@AutoLog(value = "储位表-启用储位")
	@Operation(summary="储位表-启用储位")
	@RequestMapping(value = "/enable", method = {RequestMethod.PUT, RequestMethod.POST})
	public Result<String> enable(@RequestParam(name="id",required=true) String id) {
		wmsStorageLocationsService.enable(id);
		return Result.OK("启用成功!");
	}

	/**
	 * 禁用储位
	 *
	 * @param id 储位ID
	 * @return 操作结果
	 */
	@AutoLog(value = "储位表-禁用储位")
	@Operation(summary="储位表-禁用储位")
	@RequestMapping(value = "/disable", method = {RequestMethod.PUT, RequestMethod.POST})
	public Result<String> disable(@RequestParam(name="id",required=true) String id) {
		wmsStorageLocationsService.disable(id);
		return Result.OK("禁用成功!");
	}

	/**
	 * 打印储位条码（支持按勾选ID集合或按查询条件全量打印，返回 Code 128B Base64 条码数据）
	 *
	 * @param wmsStorageLocations 查询条件（未传 ids 时按筛选条件打印全部符合条件的储位）
	 * @param ids                 勾选的储位ID（逗号分隔，传入时优先按勾选记录打印）
	 * @return 储位条码打印视图列表
	 */
	@AutoLog(value = "储位表-打印储位条码")
	@Operation(summary = "储位表-打印储位条码")
	@GetMapping(value = "/printBarcode")
	public Result<List<LocationBarcodePrintVO>> printBarcode(
			WmsStorageLocations wmsStorageLocations,
			@RequestParam(name = "ids", required = false) String ids) {
		List<LocationBarcodePrintVO> printList = wmsStorageLocationsService.printBarcode(wmsStorageLocations, ids);
		return Result.OK(printList);
	}
	
	/**
	 *  批量删除
	 *
	 * @param ids
	 * @return
	 */
	@AutoLog(value = "储位表-批量删除")
	@Operation(summary="储位表-批量删除")
	@RequiresPermissions("warehouse:wms_storage_locations:deleteBatch")
	@DeleteMapping(value = "/deleteBatch")
	public Result<String> deleteBatch(@RequestParam(name="ids",required=true) String ids) {
		this.wmsStorageLocationsService.deleteBatch(Arrays.asList(ids.split(",")));
		return Result.OK("批量删除成功!");
	}
	
	/**
	 * 通过id查询
	 *
	 * @param id
	 * @return
	 */
	//@AutoLog(value = "储位表-通过id查询")
	@Operation(summary="储位表-通过id查询")
	@GetMapping(value = "/queryById")
	public Result<WmsStorageLocations> queryById(@RequestParam(name="id",required=true) String id) {
		WmsStorageLocations wmsStorageLocations = wmsStorageLocationsService.getById(id);
		if(wmsStorageLocations==null) {
			return Result.error("未找到对应数据");
		}
		return Result.OK(wmsStorageLocations);
	}

    /**
    * 导出excel
    *
    * @param request
    * @param wmsStorageLocations
    */
    @RequiresPermissions("warehouse:wms_storage_locations:exportXls")
    @RequestMapping(value = "/exportXls")
    public ModelAndView exportXls(HttpServletRequest request, WmsStorageLocations wmsStorageLocations) {
        return super.exportXls(request, wmsStorageLocations, WmsStorageLocations.class, "储位表");
    }

    /**
      * 通过excel导入数据
    *
    * @param request
    * @param response
    * @return
    */
    @RequiresPermissions("warehouse:wms_storage_locations:importExcel")
    @RequestMapping(value = "/importExcel", method = RequestMethod.POST)
    public Result<?> importExcel(HttpServletRequest request, HttpServletResponse response) {
        return super.importExcel(request, response, WmsStorageLocations.class);
    }

}
