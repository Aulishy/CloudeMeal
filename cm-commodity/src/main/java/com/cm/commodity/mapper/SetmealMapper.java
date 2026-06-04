package com.cm.commodity.mapper;

import com.github.pagehelper.Page;
import com.cm.dto.SetmealPageQueryDTO;
import com.cm.entity.Setmeal;
import com.cm.entity.SetmealDish;
import com.cm.vo.DishItemVO;
import com.cm.vo.SetmealVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SetmealMapper {
    List<Long> getSetmealIdsByDishId(List<Long> dishIds);

    /**
     * 根据分类id查询套餐的数量
     * @param id
     * @return
     */
    @Select("select count(id) from setmeal where category_id = #{categoryId}")
    Integer countByCategoryId(Long id);

    Page<SetmealPageQueryDTO> pageQuery(SetmealPageQueryDTO setmealPageQueryDTO);

    void insertMeal(Setmeal setmeal);

    void update(Setmeal setmeal);

    Setmeal getById(Long id);


    void deleteByIds(List<Long> ids);
    /**
     * 动态条件查询套餐
     * @param setmeal
     * @return
     */
    List<Setmeal> list(Setmeal setmeal);

    /**
     * 根据套餐id查询菜品选项
     * @param setmealId
     * @return
     */
    @Select("select sd.name, sd.copies, d.image, d.description " +
            "from setmeal_dish sd left join dish d on sd.dish_id = d.id " +
            "where sd.setmeal_id = #{setmealId}")
    List<DishItemVO> getDishItemBySetmealId(Long setmealId);

}
