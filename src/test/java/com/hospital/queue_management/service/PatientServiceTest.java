package com.hospital.queue_management.service;

import com.hospital.queue_management.entity.Patient;
import com.hospital.queue_management.entity.QueueStatus;
import com.hospital.queue_management.exception.ResourceNotFoundException;
import com.hospital.queue_management.repository.PatientRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PatientServiceTest {

    @Mock
    private PatientRepository patientRepository;

    @InjectMocks
    private PatientService patientService;

    private Patient patientWithToken(int token, QueueStatus status) {
        Patient p = new Patient();
        p.setName("Test Patient");
        p.setTokenNumber(token);
        p.setStatus(status);
        return p;
    }

    @Test
    void savePatient_firstPatientOfTheDay_getsTokenOne() {
        when(patientRepository.findTopByVisitDateOrderByTokenNumberDesc(LocalDate.now()))
                .thenReturn(Optional.empty());
        when(patientRepository.save(any(Patient.class))).thenAnswer(inv -> inv.getArgument(0));

        Patient p = new Patient();
        p.setName("Asha");
        Patient saved = patientService.savePatient(p);

        assertEquals(1, saved.getTokenNumber());
        assertEquals(LocalDate.now(), saved.getVisitDate());
        assertEquals(QueueStatus.WAITING, saved.getStatus());
    }

    @Test
    void savePatient_laterPatient_getsNextTokenNumber() {
        when(patientRepository.findTopByVisitDateOrderByTokenNumberDesc(LocalDate.now()))
                .thenReturn(Optional.of(patientWithToken(5, QueueStatus.WAITING)));
        when(patientRepository.save(any(Patient.class))).thenAnswer(inv -> inv.getArgument(0));

        Patient p = new Patient();
        p.setName("Ravi");

        assertEquals(6, patientService.savePatient(p).getTokenNumber());
    }

    @Test
    void savePatient_blankName_throwsAndDoesNotSave() {
        Patient p = new Patient();
        p.setName("   ");

        assertThrows(IllegalArgumentException.class, () -> patientService.savePatient(p));
        verify(patientRepository, never()).save(any());
    }

    @Test
    void callNext_marksFirstWaitingPatientInProgress() {
        Patient waiting = patientWithToken(2, QueueStatus.WAITING);
        when(patientRepository.findFirstByVisitDateAndStatusOrderByTokenNumberAsc(
                LocalDate.now(), QueueStatus.WAITING)).thenReturn(Optional.of(waiting));
        when(patientRepository.save(any(Patient.class))).thenAnswer(inv -> inv.getArgument(0));

        Patient result = patientService.callNext();

        assertEquals(QueueStatus.IN_PROGRESS, result.getStatus());
        assertEquals(2, result.getTokenNumber());
    }

    @Test
    void callNext_emptyQueue_throwsResourceNotFound() {
        when(patientRepository.findFirstByVisitDateAndStatusOrderByTokenNumberAsc(
                LocalDate.now(), QueueStatus.WAITING)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> patientService.callNext());
        verify(patientRepository, never()).save(any());
    }

    @Test
    void completePatient_setsStatusCompleted() {
        Patient inProgress = patientWithToken(1, QueueStatus.IN_PROGRESS);
        when(patientRepository.findById(1)).thenReturn(Optional.of(inProgress));
        when(patientRepository.save(any(Patient.class))).thenAnswer(inv -> inv.getArgument(0));

        assertEquals(QueueStatus.COMPLETED, patientService.completePatient(1).getStatus());
    }

    @Test
    void getPatientById_unknownId_throwsResourceNotFound() {
        when(patientRepository.findById(99)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> patientService.getPatientById(99));
    }
}