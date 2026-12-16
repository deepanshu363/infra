using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Build
{
    public class BuildLogModel
    {
        public required int BuildRecordId { get; set; }

        [MinLength(1, ErrorMessage = "At least one message is required.")]
        public required BuildMessage[] Messages { get; set; }
    }
}
