package cn.bdqn.sys.dto;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record ListQuery(@Size(max = 100) String q, @Min(1) @Max(Integer.MAX_VALUE) long current,
                        @Min(1) @Max(100) long size) {
    public <T> Page<T> page() { return new Page<>(current, size); }
}
