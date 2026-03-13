package com.example.salary_offer_analyzer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class AnalyzeService {


    private final ChatClient chatClient;
    private final ObjectMapper mapper = new ObjectMapper();

    public AnalyzeService(ChatClient.Builder builder) {
        this.chatClient = builder.build();
    }

    public String analyzePdf(MultipartFile file) {
        try {

            byte[] bytes = file.getBytes();
            try (PDDocument pdf = Loader.loadPDF(bytes)) {
                String pdfText = new PDFTextStripper().getText(pdf);

                String prompt = """
                    You are a job offer and salary negotiation expert. Analyze the following offer text and
                     return ONLY a strict JSON object with the following fields:

                    {
                      "recommendedBaseSalary": number,
                      "negotiationItems": string[],
                      "missingBenefits": string[],
                      "riskFlags": string[],
                      "talkTracks": string[],
                      "confidenceNote": string
                    }

                    Do NOT add explanations or text outside the JSON.
                    """;

                String raw = chatClient
                        .prompt()
                        .system(prompt)
                        .user("Offer Text:\n" + pdfText)
                        .call()
                        .content();

                String json = extractJsonOnly(raw);
                JsonNode root = mapper.readTree(json);
                return mapper.writeValueAsString(root);
            }

        } catch (Exception e) {
            return "{ \"error\": \"" + e.getMessage().replace("\"", "'") + "\" }";
        }
    }

    private String extractJsonOnly(String output) throws Exception {
        int start = output.indexOf('{');
        int end = output.lastIndexOf('}');
        if (start < 0 || end < 0 || start >= end) {
            throw new IllegalStateException("Model did not return JSON");
        }
        String json = output.substring(start, end + 1);
        mapper.readTree(json);
        return json;
    }
}