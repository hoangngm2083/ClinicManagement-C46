package com.clinic.c46.clinical.examination.application.service.examination;

import com.clinic.c46.clinical.contract.dto.ExamDetailsDto;
import com.clinic.c46.clinical.examination.application.port.in.ExamDetailsLookup;
import com.clinic.c46.clinical.examination.application.port.out.ExamViewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ExamDetailsLookupImpl implements ExamDetailsLookup {

    private final ExamViewRepository examViewRepository;
    private final ExamMapper examMapper;

    @Override
    public Optional<ExamDetailsDto> findDetailsById(String examId) {
        return examViewRepository.findByIdWithResults(examId)
                .map(examMapper::toExamDetailsDto);
    }

    @Override
    public boolean exists(String examId) {
        return examViewRepository.existsById(examId);
    }
}
