package kr.or.dev.controller;

import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.dto.files.FileAccessDto;
import kr.or.dev.entity.files.Files;
import kr.or.dev.entity.group.project.Project;
import kr.or.dev.service.FilesService;
import kr.or.dev.service.ProjectService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Controller
@RequiredArgsConstructor
@RequestMapping("/files")
public class FilesController {

    private final FilesService filesService;
    private final ProjectService projectService;

    @GetMapping("/view")
    public ResponseEntity<Resource> view(
            @RequestParam("files_no") Long filesNo,
            @AuthenticationPrincipal UserDetailsImpl userDetails
    ) throws IOException {
        return fileResponse(filesService.getReadableFile(filesNo, userDetails.getMember().getMem_id()), true);
    }

    @GetMapping("fileBox")
    public String filesBox(
            @AuthenticationPrincipal UserDetailsImpl userDetails,
            Model model
    ) {
        String memberId = userDetails.getUsername();
        List<Files> filesList = filesService.getFilesOwnedBy(memberId, memberId);
        model.addAttribute("filesList", filesList);
        return "fileBox";
    }

    @GetMapping("/proFilesBox")
    public String proFileBox(
            @RequestParam("pro_no") Long projectNo,
            @AuthenticationPrincipal UserDetailsImpl userDetails,
            Model model
    ) {
        String memberId = userDetails.getMember().getMem_id();
        Project project = projectService.getProDetailForMember(projectNo, memberId);
        List<Files> filesList = filesService.getReadableProjectFiles(projectNo, memberId);

        model.addAttribute("filesKind", "project");
        model.addAttribute("project", project);
        model.addAttribute("filesList", filesList);
        return "fileBox";
    }

    @GetMapping("/download")
    public ResponseEntity<Resource> fileDownload(
            @RequestParam("files_no") Long filesNo,
            @AuthenticationPrincipal UserDetailsImpl userDetails
    ) throws IOException {
        return fileResponse(filesService.getReadableFile(filesNo, userDetails.getMember().getMem_id()), false);
    }

    private ResponseEntity<Resource> fileResponse(FileAccessDto fileAccess, boolean inlineRequested) throws IOException {
        boolean inline = inlineRequested && fileAccess.inlineAllowed();
        ContentDisposition disposition = (inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(fileAccess.downloadName(), StandardCharsets.UTF_8)
                .build();
        Resource resource = new ByteArrayResource(fileAccess.content());

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(fileAccess.contentType()))
                .contentLength(fileAccess.content().length)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(resource);
    }
}
