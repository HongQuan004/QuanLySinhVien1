package com.studentmanagement.enrollmentservice.controller;

import com.studentmanagement.enrollmentservice.model.Enrollment;
import com.studentmanagement.enrollmentservice.repository.EnrollmentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.List;

@RestController
@RequestMapping("/api/enrollments")
public class EnrollmentController {

    @Autowired
    private EnrollmentRepository enrollmentRepository;

    @Autowired
    private WebClient.Builder webClientBuilder;

   @PostMapping
public Mono<ResponseEntity<?>> createEnrollment(@RequestBody Enrollment enrollment) {
    // Sử dụng retrieve().toBodilessEntity() để chỉ kiểm tra status code
    Mono<Boolean> studentExistsMono = webClientBuilder.build().get()
            .uri("http://student-service/api/students/{id}", enrollment.getStudentId())
            .retrieve()
            .toBodilessEntity() // Chỉ lấy header và status, không lấy body
            .map(response -> response.getStatusCode().is2xxSuccessful()) // Trả về true nếu status là 2xx
            .doOnError(e -> log.error("Error checking student existence", e)) // Log lỗi
            .onErrorResume(e -> Mono.just(false));

    Mono<Boolean> courseExistsMono = webClientBuilder.build().get()
            .uri("http://course-service/api/courses/{id}", enrollment.getCourseId())
            .retrieve()
            .toBodilessEntity()
            .map(response -> response.getStatusCode().is2xxSuccessful())
            .doOnError(e -> log.error("Error checking course existence", e))
            .onErrorResume(e -> Mono.just(false));

    return Mono.zip(studentExistsMono, courseExistsMono)
        .flatMap(tuple -> {
            boolean studentExists = tuple.getT1();
            boolean courseExists = tuple.getT2();

            if (studentExists && courseExists) {
                Enrollment savedEnrollment = enrollmentRepository.save(enrollment);
                return Mono.just(new ResponseEntity<>(savedEnrollment, HttpStatus.CREATED));
            } else {
                // Trả về đối tượng JSON cho lỗi
                Map<String, String> errorResponse = new HashMap<>();
                errorResponse.put("message", "Invalid request");
                if (!studentExists) errorResponse.put("studentError", "Student ID not found or student-service is unavailable.");
                if (!courseExists) errorResponse.put("courseError", "Course ID not found or course-service is unavailable.");
                return Mono.just(new ResponseEntity<>(errorResponse, HttpStatus.BAD_REQUEST));
            }
        });
}

    @GetMapping("/student/{studentId}")
    public ResponseEntity<List<Enrollment>> getEnrollmentsByStudentId(@PathVariable Long studentId) {
        List<Enrollment> enrollments = enrollmentRepository.findByStudentId(studentId);
        return new ResponseEntity<>(enrollments, HttpStatus.OK);
    }
}