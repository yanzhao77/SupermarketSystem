package cn.bdqn.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MybatisPlusConfig {
    @Bean
    MybatisPlusInterceptor mybatisPlusInterceptor() {
        var plugins = new MybatisPlusInterceptor();
        var paging = new PaginationInnerInterceptor(DbType.MYSQL);
        paging.setMaxLimit(100L);
        plugins.addInnerInterceptor(paging);
        return plugins;
    }
}
