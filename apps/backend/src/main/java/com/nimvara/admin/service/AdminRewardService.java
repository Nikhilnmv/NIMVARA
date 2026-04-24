package com.nimvara.admin.service;

import com.nimvara.admin.dto.RewardForm;
import com.nimvara.common.exception.ResourceNotFoundException;
import com.nimvara.reward.model.Reward;
import com.nimvara.reward.repository.RewardRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminRewardService {

    private final RewardRepository rewardRepository;
    @Value("${app.storage.location:uploads}")
    private String storageLocation;

    public List<Reward> listRewards() {
        return rewardRepository.findAll();
    }

    public Reward getReward(Long id) {
        return rewardRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Reward not found: " + id));
    }

    public RewardForm newForm() {
        return RewardForm.builder()
                .active(true)
                .build();
    }

    public RewardForm toForm(Reward reward) {
        return RewardForm.builder()
                .name(reward.getName())
                .description(reward.getDescription())
                .pointsCost(reward.getPointsCost())
                .active(reward.getActive())
                .rewardCode(reward.getRewardCode())
                .build();
    }

    private String handleFileUpload(org.springframework.web.multipart.MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        try {
            java.nio.file.Path uploadDir = java.nio.file.Paths.get(storageLocation, "rewards").toAbsolutePath().normalize();
            java.nio.file.Files.createDirectories(uploadDir);
            
            String originalFilename = org.springframework.util.StringUtils.cleanPath(file.getOriginalFilename() != null ? file.getOriginalFilename() : "image.jpg");
            String filename = java.util.UUID.randomUUID().toString() + "_" + originalFilename;
            java.nio.file.Path targetLocation = uploadDir.resolve(filename);
            
            java.nio.file.Files.copy(file.getInputStream(), targetLocation, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            return "/uploads/rewards/" + filename;
        } catch (java.io.IOException ex) {
            log.error("Could not store file", ex);
            return null;
        }
    }

    @Transactional
    public void createReward(RewardForm form) {
        String uploadedUrl = handleFileUpload(form.getImageFile());
        
        Reward reward = Reward.builder()
                .name(form.getName())
                .description(form.getDescription())
                .pointsCost(form.getPointsCost())
                .active(form.getActive() != null ? form.getActive() : true)
                .rewardCode(form.getRewardCode())
                .imageUrl(uploadedUrl)
                .build();
        rewardRepository.save(reward);
        log.info("[AdminReward] Created reward '{}' ({} pts)", reward.getName(), reward.getPointsCost());
    }

    @Transactional
    public void updateReward(Long id, RewardForm form) {
        Reward reward = getReward(id);
        
        String uploadedUrl = handleFileUpload(form.getImageFile());
        if (uploadedUrl != null) {
            reward.setImageUrl(uploadedUrl);
        }
        
        reward.setName(form.getName());
        reward.setDescription(form.getDescription());
        reward.setPointsCost(form.getPointsCost());
        reward.setActive(form.getActive() != null ? form.getActive() : reward.getActive());
        reward.setRewardCode(form.getRewardCode());
        
        rewardRepository.save(reward);
        log.info("[AdminReward] Updated reward '{}' (id={})", reward.getName(), id);
    }

    @Transactional
    public void deactivateReward(Long id) {
        Reward reward = getReward(id);
        reward.setActive(false);
        rewardRepository.save(reward);
        log.info("[AdminReward] Deactivated reward '{}' (id={})", reward.getName(), id);
    }
}
