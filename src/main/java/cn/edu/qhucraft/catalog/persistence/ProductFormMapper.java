package cn.edu.qhucraft.catalog.persistence;

import cn.edu.qhucraft.catalog.persistence.row.FormRow;

import java.util.List;

/**
 * 商品形式字典查询 Mapper。
 */
public interface ProductFormMapper {

    /**
     * 全部形式字典，按排序号、id 升序。
     */
    List<FormRow> listAllForms();
}
