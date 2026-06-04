package com.cm.aspect;

import com.cm.annotation.AutoFill;
import com.cm.context.BaseContext;
import com.cm.enumeration.OperationType;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;
import java.lang.reflect.Method;
import java.time.LocalDateTime;

/**
 * 自定义切面，实现公共字段自动填充处理逻辑
 */
@Aspect
@Component
@Slf4j
public class AutoFillAspect {

    /**
     * 切入点：拦截 com.cm.*.mapper 包下所有带有 @AutoFill 注解的方法
     */
    @Pointcut("execution(* com.cm.*.mapper.*.*(..)) && @annotation(com.cm.annotation.AutoFill)")
    public void autoFillPointCut() {}

    /**
     * 前置通知，在执行 Mapper 方法前进行公共字段赋值
     */
    @Before("autoFillPointCut()")
    public void autoFill(JoinPoint joinPoint) {
        log.info("开始进行公共字段自动填充...");

        // 1. 获取当前拦截到的方法上的数据库操作类型 (INSERT 或 UPDATE)
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        AutoFill autoFill = signature.getMethod().getAnnotation(AutoFill.class);
        OperationType operationType = autoFill.value();

        // 2. 获取当前拦截到的方法的参数 (即实体对象，通常是第一个参数)
        Object[] args = joinPoint.getArgs();
        if (args == null || args.length == 0) {
            return;
        }
        Object entity = args[0];

        // 3. 准备填充的数据 (时间和当前登录用户的 ID)
        LocalDateTime now = LocalDateTime.now();
        Long currentId = BaseContext.getCurrentId(); // 从 ThreadLocal 中获取当前用户ID

        // 4. 根据操作类型，通过反射为实体对象的属性赋值
        try {
            // 不管是新增还是修改，都需要更新时间和修改人
            Method setUpdateTime = entity.getClass().getDeclaredMethod("setUpdateTime", LocalDateTime.class);
            Method setUpdateUser = entity.getClass().getDeclaredMethod("setUpdateUser", Long.class);
            setUpdateTime.invoke(entity, now);
            setUpdateUser.invoke(entity, currentId);

            // 如果是新增操作，额外还需要创建时间和创建人
            if (operationType == OperationType.INSERT) {
                Method setCreateTime = entity.getClass().getDeclaredMethod("setCreateTime", LocalDateTime.class);
                Method setCreateUser = entity.getClass().getDeclaredMethod("setCreateUser", Long.class);
                setCreateTime.invoke(entity, now);
                setCreateUser.invoke(entity, currentId);
            }
        } catch (Exception e) {
            log.error("公共字段自动填充失败: {}", e.getMessage());
        }
    }
}