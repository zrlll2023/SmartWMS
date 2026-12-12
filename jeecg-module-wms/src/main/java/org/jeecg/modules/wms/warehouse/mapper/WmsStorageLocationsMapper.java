package org.jeecg.modules.wms.warehouse.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.jeecg.modules.wms.warehouse.entity.WmsStorageLocations;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

/**
 * @Description: 储位表
 * @Author: jeecg-boot
 * @Date:   2026-09-06
 * @Version: V1.0
 */
public interface WmsStorageLocationsMapper extends BaseMapper<WmsStorageLocations> {

    /**
     * 联表查询储位列表（关联所属仓库名称与所属储区名称）
     *
     * @param wmsStorageLocations 查询条件
     * @return 储位列表
     */
    List<WmsStorageLocations> queryList(WmsStorageLocations wmsStorageLocations);

    /**
     * 按储位ID集合联表查询储位列表（用于勾选打印储位条码）
     *
     * @param ids 储位ID集合
     * @return 储位列表
     */
    List<WmsStorageLocations> queryListByIds(@Param("ids") List<String> ids);

}
