package com.digniche.muntum.curation.service;

import com.digniche.muntum.curation.dto.response.CurationImageResponse;
import com.digniche.muntum.curation.dto.response.PublicCurationDetailResponse;
import com.digniche.muntum.curation.dto.response.PublicCurationSummaryResponse;
import com.digniche.muntum.curation.entity.Curation;
import com.digniche.muntum.curation.entity.CurationPublicationStatus;
import com.digniche.muntum.curation.repository.CurationRepository;
import com.digniche.muntum.curationlike.dto.response.CurationLikeResponse;
import com.digniche.muntum.curationlike.service.CurationLikeQueryService;
import com.digniche.muntum.global.PageResponse;
import com.digniche.muntum.global.exception.BusinessException;
import com.digniche.muntum.global.exception.ErrorCode;
import com.digniche.muntum.program.entity.ProgramStatus;
import com.digniche.muntum.program.repository.ProgramRepository;
import com.digniche.muntum.user.dto.response.CuratorProfileResponse;
import com.digniche.muntum.user.service.CuratorProfileService;
import com.digniche.muntum.curation.dto.response.PublicCurationFeedResponse;
import com.digniche.muntum.program.service.ProgramImageService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 공개 큐레이션 조회 서비스
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PublicCurationQueryService {

    private static final List<ProgramStatus> PUBLIC_VIEWABLE_STATUSES =
            List.of(ProgramStatus.ACTIVE, ProgramStatus.ENDED);

    private final CurationRepository curationRepository;
    private final CurationImageService curationImageService;
    private final CuratorProfileService curatorProfileService;
    private final ProgramRepository programRepository;
    private final CurationLikeQueryService curationLikeQueryService;
    private final ProgramImageService programImageService;

    /**
     * 프로그램과 연결된 큐레이션 목록 조회
     */
    public PageResponse<PublicCurationSummaryResponse> getCurations(UUID programId, UUID userId, int page, int size) {
        // 공개된 프로그램인지 확인
        validatePublicProgram(programId);
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "reviewedAt"));

        // 프로그램과 연결된 큐레이션들 중 게시된 것들만 조회
        Page<Curation> curations = curationRepository.findByProgram_IdAndPublicationStatusAndDeletedAtIsNull(
                        programId,
                        CurationPublicationStatus.PUBLISHED,
                        pageable
                );

        List<PublicCurationSummaryResponse> content = toSummaries(curations.getContent(), userId);
        Page<PublicCurationSummaryResponse> responsePage = new PageImpl<>(content, pageable, curations.getTotalElements());

        return PageResponse.from(responsePage);
    }

    /**
     * 전체 공개 큐레이션 피드 조회
     */
    public PageResponse<PublicCurationFeedResponse> getFeed(
            UUID userId, int page, int size
    ) {
        // 1. 공개 큐레이션 페이징 조회
        Pageable pageable = PageRequest.of(page, size);

        Page<Curation> curations = curationRepository.findPublicFeed(
                CurationPublicationStatus.PUBLISHED,
                PUBLIC_VIEWABLE_STATUSES,
                pageable
        );

        // 2. 조회된 데이터를 피드 응답으로 변환
        Page<PublicCurationFeedResponse> responsePage = toFeedResponses(curations, userId);

        return PageResponse.from(responsePage);
    }

    public List<PublicCurationSummaryResponse> getAllSummaries(UUID programId, UUID userId) {
        List<Curation> curations = curationRepository.findAllByProgram_IdAndPublicationStatusAndDeletedAtIsNullOrderByReviewedAtDesc(
                                        programId,
                                        CurationPublicationStatus.PUBLISHED
                                    );

        return toSummaries(curations, userId);
    }


    public PublicCurationDetailResponse getCuration(UUID programId, UUID curationId, UUID userId) {
        validatePublicProgram(programId);

        Curation curation = curationRepository.findByIdAndProgram_IdAndPublicationStatusAndDeletedAtIsNull(
                                                    curationId,
                                                    programId,
                                                    CurationPublicationStatus.PUBLISHED
                                             )
                                             .orElseThrow(() -> new BusinessException(ErrorCode.CURATION_NOT_FOUND));

        CuratorProfileResponse curator = curatorProfileService.getCurationAuthorProfile(curation.getCuratorId());

        List<CurationImageResponse> images = curationImageService.getOrderedImages(curationId);
        CurationLikeResponse like = curationLikeQueryService.getLike(curation, userId);

        return PublicCurationDetailResponse.from(curation, curator, images, like);
    }


    private List<PublicCurationSummaryResponse> toSummaries(List<Curation> curations, UUID userId) {
        List<UUID> curationIds = curations.stream().map(Curation::getId).toList();
        List<UUID> curatorIds = curations.stream().map(Curation::getCuratorId).distinct().toList();

        Map<UUID, CuratorProfileResponse> curatorMap =curatorProfileService.getCurationAuthorProfiles(curatorIds);
        Map<UUID, String> thumbnailMap = curationImageService.getThumbnailMap(curationIds);
        Map<UUID, CurationLikeResponse> likeMap = curationLikeQueryService.getLikes(curations, userId);

        return curations.stream().map(curation ->
                        PublicCurationSummaryResponse.from(
                                curation,
                                curatorMap.get(curation.getCuratorId()),
                                thumbnailMap.get(curation.getId()),
                                likeMap.get(curation.getId())
                        )
                )
                .toList();
    }

    // 프로그램 유효성 검증 : 삭제되지 않은 / 공개된 프로그램인지
    private void validatePublicProgram(UUID programId) {
        programRepository.findByIdAndDeletedAtIsNullAndStatusIn(programId, PUBLIC_VIEWABLE_STATUSES)
                .orElseThrow(() -> new BusinessException(ErrorCode.PROGRAM_NOT_FOUND));
    }

    /**
     * 공개 큐레이션 피드 응답 조립
     */
    private Page<PublicCurationFeedResponse> toFeedResponses(
            Page<Curation> curations, UUID userId
    ) {
        List<Curation> content = curations.getContent();

        // 1. 일괄 조회에 필요한 ID 추출
        List<UUID> curationIds = content.stream()
                .map(Curation::getId)
                .toList();

        List<UUID> curatorIds = content.stream()
                .map(Curation::getCuratorId)
                .distinct()
                .toList();

        List<UUID> programIds = content.stream()
                .map(curation -> curation.getProgram().getId())
                .distinct()
                .toList();

        // 2. 관련 데이터 일괄 조회
        Map<UUID, CuratorProfileResponse> curatorMap =
                curatorProfileService.getCurationAuthorProfiles(curatorIds);

        Map<UUID, List<CurationImageResponse>> imagesMap =
                curationImageService.getImagesMap(curationIds);

        Map<UUID, String> programThumbnailMap =
                programImageService.getThumbnailMap(programIds);

        Map<UUID, CurationLikeResponse> likeMap =
                curationLikeQueryService.getLikes(content, userId);

        // 3. 큐레이션별 응답 DTO 조립
        return curations.map(curation ->
                PublicCurationFeedResponse.from(
                        curation,
                        curatorMap.get(curation.getCuratorId()),
                        imagesMap.getOrDefault(
                                curation.getId(), List.of()
                        ),
                        programThumbnailMap.get(
                                curation.getProgram().getId()
                        ),
                        likeMap.get(curation.getId())
                )
        );
    }
}