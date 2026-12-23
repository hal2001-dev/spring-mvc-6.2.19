package com.example.xiper.common.file;

import com.example.xiper.common.sql.GeneratedKey;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** attachment 테이블. SQL 은 resources/mapper/AttachmentMapper.xml. */
@Mapper
public interface AttachmentMapper {

    /** 표시 순서대로. */
    List<Attachment> findAll(@Param("serviceId") String serviceId, @Param("refId") long refId);

    /** id 만으로 찾지 않는다 — 다른 글의 파일을 주소만 바꿔 받지 못하게. */
    Optional<Attachment> findOne(@Param("serviceId") String serviceId, @Param("refId") long refId, @Param("id") long id);

    default long insert(Attachment file) {
        GeneratedKey key = new GeneratedKey();
        insertRow(file.serviceId(), file.refId(), file.fileName(), file.fileSize(), file.storedPath(),
                file.sortOrder(), file.createdBy(), key);
        return key.getId();
    }

    /** {@link #insert} 의 SQL. 생성된 id 는 key 에 담긴다. */
    int insertRow(@Param("serviceId") String serviceId, @Param("refId") long refId, @Param("fileName") String fileName,
                  @Param("fileSize") long fileSize, @Param("storedPath") String storedPath,
                  @Param("sortOrder") int sortOrder, @Param("createdBy") String createdBy, @Param("key") GeneratedKey key);

    int updateSortOrder(@Param("id") long id, @Param("sortOrder") int sortOrder);

    int delete(@Param("id") long id);

    int deleteAll(@Param("serviceId") String serviceId, @Param("refId") long refId);
}
