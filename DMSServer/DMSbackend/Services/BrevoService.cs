// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

using System.Net.Http.Headers;
using System.Text;
using System.Text.Encodings.Web;
using System.Text.Json;
using DMSbackend.Models;
using DMSbackend.Options;
using Microsoft.Extensions.Options;

namespace DMSbackend.Services;

public sealed class BrevoService(HttpClient httpClient, IOptions<BrevoOptions> options)
{
    public async Task SendCrashAlertAsync(
        IReadOnlyCollection<string> recipients,
        CrashAlertRequest alert,
        CancellationToken cancellationToken)
    {
        var config = options.Value;
        if (string.IsNullOrWhiteSpace(config.ApiKey))
            throw new InvalidOperationException("Server chưa cấu hình Brevo:ApiKey");
        if (string.IsNullOrWhiteSpace(config.SenderEmail))
            throw new InvalidOperationException("Server chưa cấu hình Brevo:SenderEmail");

        var payload = new
        {
            sender = new { email = config.SenderEmail, name = "DriveGuard" },
            to = recipients.Select(email => new { email }).ToArray(),
            subject = "CẢNH BÁO KHẨN CẤP: PHÁT HIỆN VA CHẠM",
            htmlContent = BuildBody(alert)
        };

        using var request = new HttpRequestMessage(HttpMethod.Post, "v3/smtp/email");
        request.Headers.Add("api-key", config.ApiKey);
        request.Headers.Accept.Add(new MediaTypeWithQualityHeaderValue("application/json"));
        request.Content = new StringContent(JsonSerializer.Serialize(payload), Encoding.UTF8, "application/json");
        using var response = await httpClient.SendAsync(request, cancellationToken);
        if (!response.IsSuccessStatusCode)
            throw new HttpRequestException($"Brevo trả về HTTP {(int)response.StatusCode}");
    }

    private static string BuildBody(CrashAlertRequest alert)
    {
        var intro = "<h3>PHÁT HIỆN VA CHẠM</h3>"
            + "<p>Ứng dụng DriveGuard ghi nhận xe vừa có va chạm mạnh và người lái không hủy cảnh báo trong 15 giây.</p>";
        if (alert.Latitude is not double lat || alert.Longitude is not double lng)
            return intro + "<p>Không xác định được vị trí hiện tại. Hãy liên lạc ngay với người lái.</p>";

        var map = $"https://www.google.com/maps/search/?api=1&query={lat},{lng}";
        return intro + $"<p>Vị trí gần nhất: <a href='{HtmlEncoder.Default.Encode(map)}'>Mở Google Maps</a></p>";
    }
}
