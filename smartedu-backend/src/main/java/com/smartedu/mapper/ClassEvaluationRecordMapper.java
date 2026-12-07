package com.smartedu.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.smartedu.entity.ClassEvaluationRecord;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ClassEvaluationRecordMapper extends BaseMapper<ClassEvaluationRecord> {

    /**
     * 物理删除某次课堂评估的学生记录。
     *
     * <p>该表有 deleted 字段（受全局逻辑删除影响），但 uk_session_student 唯一键不包含 deleted，
     * 因此重新保存时必须物理删除，否则 delete() 只是 UPDATE deleted=1，再次 insert 会撞唯一键。</p>
     */
    @Delete("DELETE FROM class_evaluation_records WHERE session_id = #{sessionId}")
    int deleteBySessionIdPhysically(@Param("sessionId") Long sessionId);
}
