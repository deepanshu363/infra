using System.ComponentModel.DataAnnotations;
using RadarBackend.Attributes;

namespace RadarBackend.Models.Local.Credential
{
    public class JenkinsCredentialModel
    {
        public required int ProductId { get; set; }
        public required string Id { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Type { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Description { get; set; }
        public string? Username { get; set; }

        [MaskValueInLogs]
        public string? Secret { get; set; }
    }
}
