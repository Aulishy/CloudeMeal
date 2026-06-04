package com.cm.commodity.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.cm.constant.MessageConstant;
import com.cm.dto.SetmealDTO;
import com.cm.dto.SetmealPageQueryDTO;
import com.cm.entity.Dish;
import com.cm.entity.Setmeal;
import com.cm.entity.SetmealDish;
import com.cm.exception.DeletionNotAllowedException;
import com.cm.commodity.mapper.SetmealDishMapper;
import com.cm.commodity.mapper.SetmealMapper;
import com.cm.result.PageResult;
import com.cm.commodity.service.SetmealService;
import com.cm.vo.DishItemVO;
import com.cm.vo.SetmealVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Slf4j
public class SetmealServiceImpl implements SetmealService {
    @Autowired
    private SetmealMapper setmealMapper;
    @Autowired
    private SetmealDishMapper setmealDishMapper;

    public PageResult pageQuery(SetmealPageQueryDTO setmealPageQueryDTO){
        log.info("分页查询：{}", setmealPageQueryDTO);
        try {
            PageHelper.startPage(setmealPageQueryDTO.getPage(),setmealPageQueryDTO.getPageSize());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        Page<SetmealPageQueryDTO> page = setmealMapper.pageQuery(setmealPageQueryDTO);
        return new PageResult(page.getTotal(),page.getResult());
    }

    @Transactional
    public void insertMeal(SetmealDTO setmealDTO){
        Setmeal setmeal = new Setmeal();
        BeanUtils.copyProperties(setmealDTO, setmeal);
        //插入套餐数据
        setmealMapper.insertMeal(setmeal);

        List<SetmealDish> setmealDishes = setmealDTO.getSetmealDishes();
        for(SetmealDish setmealDish : setmealDishes){
            setmealDish.setSetmealId(setmeal.getId());//获取刚插入的套餐每一道菜赋值
        }
        setmealDishMapper.insertMealDish(setmealDishes);
    }

    public  void update(SetmealDTO setmealDTO){
        Setmeal setmeal = new Setmeal();
        BeanUtils.copyProperties(setmealDTO, setmeal);
        setmealMapper.update(setmeal);

        setmealDishMapper.deleteBySetmealId(setmeal.getId());

        List<SetmealDish> setmealDishes = setmealDTO.getSetmealDishes();
        for(SetmealDish setmealDish : setmealDishes){
            setmealDish.setSetmealId(setmeal.getId());
        }
        setmealDishMapper.insertMealDish(setmealDishes);
    }

    @Transactional
    public SetmealVO getByIdWithDish(Long id){
        SetmealVO setmealVO = new SetmealVO();
        Setmeal setmeal = setmealMapper.getById(id);//获取套餐数据
        List<SetmealDish> setmealDishes = setmealDishMapper.getByDishId(id);
        BeanUtils.copyProperties(setmeal, setmealVO);
        setmealVO.setSetmealDishes(setmealDishes);
        return setmealVO;
    }

    @Transactional
    public void deleteBatch(List<Long> ids){
        for(Long id : ids){
            Setmeal setmeal = setmealMapper.getById(id);

            // 如果套餐状态为在售（status=1），则不能删除
            if (setmeal.getStatus() == 1) {
                throw new DeletionNotAllowedException(MessageConstant.SETMEAL_ON_SALE);
            }
        }
        setmealMapper.deleteByIds(ids);
        setmealDishMapper.deleteBySetmealIds(ids);
    }

    public void startOrStop(Integer status, Long id){

        //起售时判断是否有停售菜品
        if (status == 1) {
            List<Dish> setmealDishes = setmealDishMapper.getBySetmealId(id);//获取套餐中的所有菜品
            for (Dish setmealDish : setmealDishes) {
                if (setmealDish.getStatus() == 0) {
                    throw new DeletionNotAllowedException(MessageConstant.SETMEAL_ENABLE_FAILED);
                }
            }
            }

        Setmeal setmeal = Setmeal.builder()
                .id(id)
                .status(status)
                .build();
                setmealMapper.update(setmeal);
                log.info("套餐状态：{}", status == 1 ? "启售" : "停售");

    }

    public List<Setmeal> list(Setmeal setmeal) {
        List<Setmeal> list = setmealMapper.list(setmeal);
        return list;
    }

    /**
     * 根据id查询菜品选项
     * @param id
     * @return
     */
    public List<DishItemVO> getDishItemById(Long id) {
        return setmealMapper.getDishItemBySetmealId(id);
    }


}
