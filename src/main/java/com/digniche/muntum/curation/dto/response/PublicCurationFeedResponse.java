package com.digniche.muntum.curation.dto.response;

import com.digniche.muntum.curation.entity.Curation;
import com.digniche.muntum.curationlike.dto.response.CurationLikeResponse;
import com.digniche.muntum.program.entity.Program;
import com.digniche.muntum.user.dto.response.CuratorProfileResponse;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 공개 큐레이션 피드 응답
 */
public record PublicCurationFeedResponse(
        UUID id,
        CuratorProfileResponse curator,
        String tagline,
        String contentPreview,
        List<CurationImageResponse> images,
        ProgramSummary program,
        CurationLikeResponse like,
        LocalDateTime createdAt
) {

    public record ProgramSummary(
            UUID id,
            String title,
            String venueName,
            String thumbnailUrl
    ) {
        public static ProgramSummary from(
                Program program,
                String thumbnailUrl
        ) {
            return new ProgramSummary(
                    program.getId(),
                    program.getTitle(),
                    program.getVenueName(),
                    thumbnailUrl
            );
        }
    }

    public static PublicCurationFeedResponse from(
            Curation curation,
            CuratorProfileResponse curator,
            List<CurationImageResponse> images,
            String programThumbnailUrl,
            CurationLikeResponse like
    ) {
        return new PublicCurationFeedResponse(
                curation.getId(),
                curator,
                curation.getTagline(),
                toPreview(curation.getContent()),
                images,
                ProgramSummary.from(
                        curation.getProgram(),
                        programThumbnailUrl
                ),
                like,
                curation.getCreatedAt()
        );
    }

    private static String toPreview(String content) {
        final int maxLength = 300;

        if (content.codePointCount(0, content.length()) <= maxLength) {
            return content;
        }

        return content.substring(
                0, content.offsetByCodePoints(0, maxLength - 1)
        ) + "…";
    }
}