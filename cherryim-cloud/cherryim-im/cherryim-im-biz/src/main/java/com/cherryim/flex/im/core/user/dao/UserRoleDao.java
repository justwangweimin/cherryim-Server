package com.cherryim.flex.im.core.user.dao;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.cherryim.flex.im.domain.entity.UserRole;
import com.cherryim.flex.im.core.user.mapper.UserRoleMapper;
import org.springframework.stereotype.Service;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * <p>
 * 用户角色关系表 服务实现类
 * </p>
 *
 * @author nyh
 */
@Service
public class UserRoleDao extends ServiceImpl<UserRoleMapper, UserRole> {

	public Set<Long> listByUid(Long uid) {
		// 必须查询 role_id：原实现 select/map 都错用 getUid()，导致返回的集合里
		// 装的是 uid 自身而非角色 id，hasRole() 因此永远无法正确判断用户角色。
		return lambdaQuery()
				.eq(UserRole::getUid, uid).select(UserRole::getRoleId).list().stream().map(UserRole::getRoleId).collect(Collectors.toSet());
	}
}
