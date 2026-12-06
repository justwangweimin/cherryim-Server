package com.cherryim.flex.test.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.cherryim.basic.annotation.log.WebLog;
import com.cherryim.basic.annotation.user.LoginUser;
import com.cherryim.basic.base.R;
import com.cherryim.basic.base.controller.SuperController;
import com.cherryim.basic.interfaces.echo.EchoService;
import com.cherryim.flex.model.entity.system.SysUser;
import com.cherryim.flex.test.entity.DefGenTestTree;
import com.cherryim.flex.test.service.DefGenTestTreeService;
import com.cherryim.flex.test.vo.query.DefGenTestTreePageQuery;
import com.cherryim.flex.test.vo.result.DefGenTestTreeResultVO;
import com.cherryim.flex.test.vo.save.DefGenTestTreeSaveVO;
import com.cherryim.flex.test.vo.update.DefGenTestTreeUpdateVO;

import java.util.List;

/**
 * <p>
 * 前端控制器
 * 测试树结构
 * </p>
 *
 * @author 乾乾
 * @date 2022-04-20 00:28:30
 * @create [2022-04-20 00:28:30] [zuihou] [代码生成器生成]
 */
@Slf4j
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/defGenTestTree")
@Tag(name = "测试树结构")
public class DefGenTestTreeController extends SuperController<DefGenTestTreeService, Long, DefGenTestTree, DefGenTestTreeSaveVO,
        DefGenTestTreeUpdateVO, DefGenTestTreePageQuery, DefGenTestTreeResultVO> {
    private final EchoService echoService;

    @Override
    public EchoService getEchoService() {
        return echoService;
    }

    /**
     * 按树结构查询
     *
     * @param pageQuery 查询参数
     * @return 查询结果
     */
    @Operation(summary = "按树结构查询", description = "按树结构查询")
    @PostMapping("/tree")
    @WebLog("级联查询")
    public R<List<DefGenTestTree>> tree(@RequestBody DefGenTestTreePageQuery pageQuery) {
        return success(superService.findTree(pageQuery));
    }

    @PostMapping("/anyone/test")
    public R<Object> test(@Parameter(hidden = true) @LoginUser(isFull = true) SysUser user) {
        return success(user);
    }
}


