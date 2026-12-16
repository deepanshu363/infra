using System.ComponentModel.DataAnnotations;
using RadarBackend.Attributes;

namespace RadarBackend.Models.Local.Security
{
    public class LogInModel
    {
        [Required(AllowEmptyStrings = false)]
        public required string username { get; set; }

        [Required(AllowEmptyStrings = false)]
        [MaskValueInLogs]
        public required string password { get; set; }
    }
}
