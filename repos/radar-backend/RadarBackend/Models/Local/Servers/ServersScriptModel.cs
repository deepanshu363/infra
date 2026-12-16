using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Servers
{
    public class ServersScriptModel
    {
        [Required(AllowEmptyStrings = false)]
        public required string ScriptName { get; set; }
        public required Dictionary<string, string> Parameters { get; set; }

        [MinLength(1)]
        public required int[] ProductIds { get; set; }
    }
}
