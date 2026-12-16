using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Jenkins;
using RadarBackend.Models.Local.Provision;
using RadarBackend.Models.Local.Servers;
using RadarBackend.Models.Output.Servers;

namespace RadarBackend.Mocks
{
    public class ServerMocks
    {
        public static ProvisioningStatusModel GetProvisioningStatusModel() =>
            new ProvisioningStatusModel
            {
                Id = 1801,
                Ip = "test ip address",
                VmName = "test vm name",
                Status = "test status",
                Operation = "test operation",
            };

        public static ProvisioningLogModel GetProvisioningLogModel() =>
            new ProvisioningLogModel
            {
                Id = 3201,
                Message = "test log message",
                Operation = "test log operation",
            };

        public static ProvisionProductModel GetProvisionProductModel(int product_id = 1501, string size = "small") =>
            new ProvisionProductModel
            {
                Active = true,
                ProductId = product_id,
                TemplateName = "test template name",
                TemplateVersion = "test released version",
                VMSize = size,
            };

        public static IEnumerable<string> GetVmNames() => ["test vm one", "test vm two"];

        public static VMTemplate GetTemplate() =>
            new VMTemplate
            {
                Name = "test template name",
                Released = ["test released version"],
                Snapshots = ["test snapshot version"],
            };

        public static IEnumerable<VMTemplate> GetTemplates() => [GetTemplate()];

        public static Server GetServer(int id = 1801, int product_id = 1501) =>
            new Server
            {
                Active = true,
                Id = id,
                ProductId = product_id,
                Ip = $"test server ip {id}",
                VmSize = $"test server vm size {id}",
                VmName = $"test server vm name {id}",
                Status = 1901,
            };

        public static IEnumerable<Server> GetServers() => [GetServer(1801, 1501), GetServer(1802, 1502), GetServer(1803, 1503)];

        public static ServerStatus GetServerStatus(int id = 1901, string status = "ready") => new ServerStatus { Id = id, Status = status };

        public static IEnumerable<ServerStatus> GetServerStatuses() =>
            [GetServerStatus(1901, "ready"), GetServerStatus(1902, "provisioning"), GetServerStatus(1903, "error")];

        public static IEnumerable<ServerDto> GetServerDtos() => [GetServerDto(1501)];

        public static IEnumerable<FlatServer> GetFlatServers() =>
            new List<FlatServer>
            {
                new FlatServer
                {
                    Product = ProductMocks.GetProduct(),
                    Server = new Server
                    {
                        Active = true,
                        Id = 1801,
                        Ip = "test ip",
                        ServerImageType = "test image type",
                        ServerImageVersion = "test image version",
                        VmSize = "test vm size",
                        VmName = "test vm name",
                    },
                    Status = new ServerStatus { Status = "test status" },
                    Log = new ServerLogging
                    {
                        CreatedOn = new DateTime(2020, 1, 1, 1, 1, 1, DateTimeKind.Utc),
                        Id = 2801,
                        Message = "test log message 1",
                        Operation = "test log operation 1",
                        Type = "test log type 1",
                    },
                },
                new FlatServer
                {
                    Product = ProductMocks.GetProduct(),
                    Server = new Server
                    {
                        Active = true,
                        Id = 1801,
                        Ip = "test ip",
                        ServerImageType = "test image type",
                        ServerImageVersion = "test image version",
                        VmSize = "test vm size",
                        VmName = "test vm name",
                    },
                    Status = new ServerStatus { Status = "test status" },
                    Log = new ServerLogging
                    {
                        CreatedOn = new DateTime(2020, 2, 2, 2, 2, 2, DateTimeKind.Utc),
                        Id = 2802,
                        Message = "test log message 2",
                        Operation = "test log operation 2",
                        Type = "test log type 2",
                    },
                },
            };

        public static ServerDto GetServerDto(
            int product_id = 1501,
            int server_id = 1801,
            string template_name = "test image type",
            string template_version = "test image version",
            DateTime? createdOn = null
        ) =>
            new ServerDto
            {
                CreatedOn = createdOn.HasValue ? createdOn.Value : DateTime.MinValue,
                ProductId = product_id,
                ProductShortName = $"test product short name {product_id}",
                ProductLongName = $"test product long name {product_id}",
                ServerId = server_id,
                TemplateName = template_name,
                TemplateVersion = template_version,
                VMSize = "test vm size",
                VMName = "test vm name",
                IP = "test ip",
                Status = "test status",
                Url = $"https://jenkins.example.com/product/test_product_short_name_{product_id}",
                Active = true,
                Logs =
                [
                    new ServerLogDto
                    {
                        Timestamp = new DateTime(2020, 2, 2, 2, 2, 2, DateTimeKind.Utc),
                        Id = 2802,
                        Message = "test log message 2",
                        Operation = "test log operation 2",
                        Type = "test log type 2",
                    },
                    new ServerLogDto
                    {
                        Timestamp = new DateTime(2020, 1, 1, 1, 1, 1, DateTimeKind.Utc),
                        Id = 2801,
                        Message = "test log message 1",
                        Operation = "test log operation 1",
                        Type = "test log type 1",
                    },
                ],
            };

        public static Dictionary<string, string> GetServerScriptParameters() =>
            new Dictionary<string, string> { { "param1", "one" }, { "param2", "two" } };

        public static ServerScriptModel GetServerScriptModel(int product_id = 1501, int script_id = 3101) =>
            new ServerScriptModel
            {
                ProductId = product_id,
                ScriptName = $"test script name {script_id}",
                Parameters = GetServerScriptParameters(),
            };

        public static ServersScriptModel GetServersScriptModel() =>
            new ServersScriptModel
            {
                ScriptName = "test script name 3101",
                Parameters = new Dictionary<string, string> { { "param1", "one" }, { "param2", "two" } },
                ProductIds = new int[] { 1501, 1502 },
            };

        public static JenkinsResponse GetJenkinsResponse(int product_id = 1501) =>
            new JenkinsResponse
            {
                productId = product_id,
                error = null,
                result = "OK",
            };
    }
}
