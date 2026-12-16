using RadarBackend.Configuration;
using RadarBackend.Models.Local.Servers;

namespace RadarBackend.Models.Output.Servers
{
    public class ServerDto : Dto<int>
    {
        public DateTime CreatedOn { get; set; }
        public int ProductId { get; set; }
        public required string ProductShortName { get; set; }
        public required string ProductLongName { get; set; }
        public int ServerId { get; set; }
        public required string TemplateName { get; set; }
        public required string TemplateVersion { get; set; }
        public required string VMSize { get; set; }
        public required string IP { get; set; }
        public required string VMName { get; set; }
        public required string Status { get; set; }
        public required string Url { get; set; }
        public bool Active { get; set; }
        public required IEnumerable<ServerLogDto> Logs { get; set; }

        public override int Identity() => ServerId;

        public static ServerDto Create(FlatServer server, IIntegrationConfiguration configuration) =>
            new ServerDto
            {
                CreatedOn = server.Server.CreatedOn,
                ProductId = server.Product.ProductId,
                ProductShortName = server.Product.ProductShortName,
                ProductLongName = server.Product.ProductLongName,
                ServerId = server.Server.Id,
                TemplateName = server.Server.ServerImageType,
                TemplateVersion = server.Server.ServerImageVersion,
                VMSize = server.Server.VmSize,
                IP = server.Server.Ip,
                VMName = server.Server.VmName,
                Status = server.Status.Status,
                Url =
                    "https://"
                    + configuration.JenkinsReverseProxy
                    + "/product/"
                    + server.Product.ProductShortName.ToLower().Replace(' ', '_'),
                Active = server.Server.Active,
                Logs = new List<ServerLogDto>(),
            };
    }
}
