// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

using System.Net.Http.Headers;
using System.Text;
using System.Text.Json;
using DMSbackend.Models;
using DMSbackend.Options;
using Microsoft.Extensions.Options;

namespace DMSbackend.Services;

public sealed class GroqService(HttpClient httpClient, IOptions<GroqOptions> options)
{
    public async Task<string> AnalyzeAsync(DrivingAnalysisRequest data, CancellationToken cancellationToken)
    {
        var config = options.Value;
        if (string.IsNullOrWhiteSpace(config.ApiKey))
            throw new InvalidOperationException("Server chưa cấu hình Groq:ApiKey");

        var english = string.Equals(data.Language, "en", StringComparison.OrdinalIgnoreCase);
        var prompt = english ? $"""
            Today's safety score: {data.DailyScore}/100. 7-day average score: {data.WeeklyAverageScore}/100.
            Distractions today: {data.TodayErrors}. Yawns today: {data.Yawns}.
            Distractions above 60 km/h: {data.HighSpeed}.
            By time of day: morning {data.Morning}, afternoon {data.Afternoon}, evening {data.Evening}, night {data.Night}.
            Answer in exactly 3 lines, each starting with the label below, and nothing else:
            Risk hours: <the time of day the driver is most tired; if there were no mistakes, a short compliment>
            Speed: <a comment on mistakes at high speed>
            Advice: <one practical piece of advice>
            """ : $"""
            Điểm an toàn hôm nay: {data.DailyScore}/100. Điểm trung bình 7 ngày: {data.WeeklyAverageScore}/100.
            Tổng số lần mất tập trung hôm nay: {data.TodayErrors}. Số lần ngáp hôm nay: {data.Yawns}.
            Mất tập trung ở tốc độ cao trên 60 km/h: {data.HighSpeed}.
            Phân bố theo khung giờ: sáng {data.Morning}, chiều {data.Afternoon}, tối {data.Evening}, đêm {data.Night}.
            Trả lời đúng 3 dòng, mỗi dòng bắt đầu bằng nhãn như sau và không thêm gì khác:
            Khung giờ: <khung giờ tài xế hay mệt nhất, nếu không có lỗi thì khen ngắn>
            Tốc độ: <nhận xét về lỗi ở tốc độ cao>
            Lời khuyên: <một lời khuyên thực tế>
            """;
        var payload = new
        {
            model = config.Model,
            messages = new object[]
            {
                new
                {
                    role = "system",
                    content = english
                        ? "You are an AI assistant that analyzes driving safety. At most 20 words per line, friendly, in English, no greetings, no markdown."
                        : "Bạn là trợ lý AI phân tích an toàn lái xe. Mỗi dòng tối đa 20 từ, thân thiện, dùng tiếng Việt, không chào hỏi, không dùng markdown."
                },
                new { role = "user", content = prompt }
            }
        };

        using var request = new HttpRequestMessage(HttpMethod.Post, "openai/v1/chat/completions");
        request.Headers.Authorization = new AuthenticationHeaderValue("Bearer", config.ApiKey);
        request.Content = new StringContent(JsonSerializer.Serialize(payload), Encoding.UTF8, "application/json");
        using var response = await httpClient.SendAsync(request, cancellationToken);
        if (!response.IsSuccessStatusCode)
            throw new HttpRequestException($"Groq trả về HTTP {(int)response.StatusCode}");

        await using var stream = await response.Content.ReadAsStreamAsync(cancellationToken);
        using var json = await JsonDocument.ParseAsync(stream, cancellationToken: cancellationToken);
        var text = json.RootElement.GetProperty("choices")[0]
            .GetProperty("message").GetProperty("content").GetString()?.Trim();
        if (string.IsNullOrWhiteSpace(text))
            throw new HttpRequestException("Groq không trả về nội dung");
        return text.Replace("*", string.Empty);
    }
}
