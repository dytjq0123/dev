package kr.or.dev.controller;

import kr.or.dev.config.ChatWebSocketHandler;
import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.dto.chat.ChatEventDto;
import kr.or.dev.dto.chat.ChatFileAccessDto;
import kr.or.dev.dto.chat.ChatMemberDto;
import kr.or.dev.dto.chat.ChatRoomDto;
import kr.or.dev.dto.chat.ChatSummaryDto;
import kr.or.dev.dto.chat.ChatUpdateDto;
import kr.or.dev.service.ChatConService;
import kr.or.dev.service.ChatFileService;
import kr.or.dev.service.ChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@Controller
@RequiredArgsConstructor
@RequestMapping("/chat")
public class ChatController {

    private final ChatService chatService;
    private final ChatConService chatConService;
    private final ChatFileService chatFileService;
    private final ChatWebSocketHandler chatWebSocketHandler;

    @PostMapping("/search")
    @ResponseBody
    public Map<String, List<ChatSummaryDto>> chatList(@AuthenticationPrincipal UserDetailsImpl userDetails) {
        return Map.of("chatList", chatService.getChatList(actorId(userDetails)));
    }

    @GetMapping("/createChat")
    public String createChat(@AuthenticationPrincipal UserDetailsImpl userDetails, Model model) {
        model.addAttribute("recipients", chatService.getChatCreationRecipients(actorId(userDetails)));
        return "chat/createChat";
    }

    @PostMapping("/insertMulti")
    public String insertMulti(@RequestParam("ptn") List<String> recipientIds,
                              @AuthenticationPrincipal UserDetailsImpl userDetails) {
        long chatNo = chatService.createChat(actorId(userDetails), null, recipientIds);
        return "redirect:/chat/detail?chat_no=" + chatNo;
    }

    @PostMapping("/insert")
    public String insertChat(@RequestParam("ptn_id") String recipientId,
                             @RequestParam(value = "chat_title", required = false) String title,
                             @AuthenticationPrincipal UserDetailsImpl userDetails) {
        long chatNo = chatService.createChat(actorId(userDetails), title, List.of(recipientId));
        return "redirect:/chat/detail?chat_no=" + chatNo;
    }

    @GetMapping("/detail")
    public String detailChat(@RequestParam("chat_no") Long chatNo,
                             @AuthenticationPrincipal UserDetailsImpl userDetails,
                             Model model) {
        ChatRoomDto room = chatService.getRoom(chatNo, actorId(userDetails));
        model.addAttribute("room", room);
        model.addAttribute("currentMemberId", actorId(userDetails));
        return "chat/chatRoom";
    }

    @PostMapping("/deleteChat")
    @ResponseBody
    public long leaveChat(@RequestParam("chat_no") Long chatNo,
                          @AuthenticationPrincipal UserDetailsImpl userDetails) {
        chatService.leave(chatNo, actorId(userDetails));
        chatWebSocketHandler.closeActorSessions(chatNo, actorId(userDetails));
        return chatNo;
    }

    @PostMapping("/insertChatCon")
    @ResponseBody
    public ChatEventDto insertChatCon(@RequestParam("msg") String content,
                                      @RequestParam("chat_no") Long chatNo,
                                      @AuthenticationPrincipal UserDetailsImpl userDetails) {
        ChatEventDto event = chatConService.insertChatCon(chatNo, content, actorId(userDetails));
        chatWebSocketHandler.publish(chatNo, event);
        return event;
    }

    @PostMapping("/insertChatFile")
    @ResponseBody
    public ChatEventDto insertChatFile(@RequestParam("sendFile") MultipartFile sendFile,
                                       @RequestParam("chat_no") Long chatNo,
                                       @AuthenticationPrincipal UserDetailsImpl userDetails) {
        ChatEventDto event = chatFileService.insertChatFile(sendFile, chatNo, actorId(userDetails));
        chatWebSocketHandler.publish(chatNo, event);
        return event;
    }

    @PostMapping("/chatUserList")
    @ResponseBody
    public Map<String, List<ChatMemberDto>> chatUserList(@RequestParam("chat_no") Long chatNo,
                                                         @AuthenticationPrincipal UserDetailsImpl userDetails) {
        return Map.of("chatUserList", chatService.memberList(chatNo, actorId(userDetails)));
    }

    @GetMapping("/img")
    @ResponseBody
    public ResponseEntity<byte[]> image(@RequestParam("chat_file_no") Long chatFileNo,
                                        @AuthenticationPrincipal UserDetailsImpl userDetails) {
        ChatFileAccessDto file = chatFileService.getReadableFile(chatFileNo, actorId(userDetails));
        if (!file.inlineAllowed()) {
            throw new NoSuchElementException("Chat image not found");
        }
        return ResponseEntity.ok()
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .contentType(MediaType.parseMediaType(file.contentType()))
                .body(file.content());
    }

    @GetMapping("/fileDownload")
    @ResponseBody
    public ResponseEntity<byte[]> fileDownload(@RequestParam("chat_file_no") Long chatFileNo,
                                               @AuthenticationPrincipal UserDetailsImpl userDetails) {
        ChatFileAccessDto file = chatFileService.getReadableFile(chatFileNo, actorId(userDetails));
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.downloadName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(file.content());
    }

    @PostMapping("/chatModify")
    @ResponseBody
    public Map<String, String> chatModify(@ModelAttribute ChatUpdateDto update,
                                          @AuthenticationPrincipal UserDetailsImpl userDetails) {
        chatService.rename(update.getChat_no(), update.getChat_title(), actorId(userDetails));
        return Map.of("chat_title", update.getChat_title().trim());
    }

    private String actorId(UserDetailsImpl userDetails) {
        return userDetails.getUsername();
    }
}
