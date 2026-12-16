using System.Text.Json;
using Provisioner.Models.Radar;

namespace Provisioner.Libraries.impl
{
    public class Radar(IRequest request, ILogger<Radar> logger, ISettings settings) : IRadar
    {
        public async Task<string> GetConfigValueAsync(string key)
        {
            logger.LogDebug("Getting Radar config with key '{key}'.", key);
            var url = $"{settings.RadarUrl}api/buildconfiguration/getvalue?key={key}";
            var value = await request.GetAsync<string>(url, settings.RadarToken);
            logger.LogDebug("Received Radar config with '{key}' value '{value}.'", key, value);
            return value;
        }

        public async Task ReportErrorAsync(int id, string message, string operation)
        {
            logger.LogDebug(
                "Reporting error to Radar '{id}', '{message}', '{operation}'",
                id,
                message,
                operation
            );
            var payload = new ErrorPayload
            {
                Id = id,
                Message = message,
                Operation = operation,
            };
            var url = $"{settings.RadarUrl}api/Provisioning/Error";
            await request.PostAsync<ErrorPayload>(url, payload, settings.RadarToken);
        }

        public async Task ReportSuccessAsync(int id, string status, string? ip, string operation)
        {
            logger.LogDebug(
                "Reporting success to Radar '{id}', '{status}', '{ip}', '{operation}'.",
                id,
                status,
                ip,
                operation
            );
            var payload = new SuccessPayload
            {
                Id = id,
                Status = status,
                IP = ip,
                Operation = operation,
            };
            var url = $"{settings.RadarUrl}api/Provisioning/Success";
            await request.PostAsync<SuccessPayload>(url, payload, settings.RadarToken);
        }
    }
}
