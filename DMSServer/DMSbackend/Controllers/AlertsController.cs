// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

using System.Collections.Concurrent;
using System.Security.Claims;
using DMSbackend.Models;
using DMSbackend.Services;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.RateLimiting;

namespace DMSbackend.Controllers;

[ApiController]
[Authorize]
[Route("api/send-crash-alert")]
public sealed class AlertsController(
    FirestoreContactsService contactsService,
    BrevoService brevo,
    ILogger<AlertsController> logger) : ControllerBase
{
    private const int MaxAlertsPerDay = 5;
    private static readonly TimeSpan Cooldown = TimeSpan.FromSeconds(30);
    private static readonly ConcurrentDictionary<string, DateTime> LastAlertByUser = new();
    private static readonly ConcurrentDictionary<string, DailyCount> AlertsTodayByUser = new();

    private sealed record DailyCount(DateOnly Day, int Count);

    [HttpPost]
    [EnableRateLimiting("alerts")]
    public async Task<ActionResult<OperationResponse>> Send(
        [FromBody] CrashAlertRequest request,
        CancellationToken cancellationToken)
    {
        var uid = User.FindFirstValue("user_id") ?? User.FindFirstValue("sub");
        var idToken = BearerToken();
        if (string.IsNullOrWhiteSpace(uid) || string.IsNullOrWhiteSpace(idToken)) return Unauthorized();

        if (User.FindFirstValue("email_verified") != "true")
            return StatusCode(403, new { message = "Cần xác minh email tài khoản trước khi gửi cảnh báo" });

        var now = DateTime.UtcNow;
        if (LastAlertByUser.TryGetValue(uid, out var previous) && now - previous < Cooldown)
            return StatusCode(429, new { message = "Cảnh báo đang trong thời gian chờ" });
        if (SentToday(uid, now) >= MaxAlertsPerDay)
            return StatusCode(429, new { message = "Đã đạt giới hạn 5 cảnh báo mỗi ngày" });

        try
        {
            var contacts = await contactsService.GetContactsAsync(uid, idToken, cancellationToken);
            if (contacts.Count == 0)
                return BadRequest(new { message = "Tài khoản chưa có email liên hệ khẩn cấp" });
            await brevo.SendCrashAlertAsync(contacts, request, cancellationToken);
            LastAlertByUser[uid] = now;
            CountAlert(uid, now);
            return Ok(new OperationResponse(true));
        }
        catch (InvalidOperationException exception)
        {
            logger.LogError(exception, "Brevo chưa được cấu hình");
            return Problem("Dịch vụ email chưa được cấu hình", statusCode: 503);
        }
        catch (HttpRequestException exception)
        {
            logger.LogWarning(exception, "Gửi cảnh báo thất bại cho UID {Uid}", uid);
            return Problem("Không thể gửi cảnh báo", statusCode: 502);
        }
    }

    private string BearerToken()
    {
        var authorization = Request.Headers.Authorization.ToString();
        return authorization.StartsWith("Bearer ", StringComparison.OrdinalIgnoreCase)
            ? authorization[7..].Trim()
            : string.Empty;
    }

    private static int SentToday(string uid, DateTime now)
    {
        var today = DateOnly.FromDateTime(now);
        return AlertsTodayByUser.TryGetValue(uid, out var count) && count.Day == today ? count.Count : 0;
    }

    private static void CountAlert(string uid, DateTime now)
    {
        var today = DateOnly.FromDateTime(now);
        AlertsTodayByUser.AddOrUpdate(
            uid,
            _ => new DailyCount(today, 1),
            (_, old) => old.Day == today ? old with { Count = old.Count + 1 } : new DailyCount(today, 1));
    }
}
