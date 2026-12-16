using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Servers
{
    public class ServerScriptModel
    {
        public required int ProductId { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string ScriptName { get; set; }
        public required Dictionary<string, string> Parameters { get; set; }
    }
}
