using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.QwietAi
{
    public class QwietAiScanModel
    {
        public required int Id { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string AppName { get; set; }
        public string? Branch { get; set; }
        public required DateTime Timestamp { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Location { get; set; }
        public required int BuildRecordId { get; set; }
        public int? SourceCodeId { get; set; }
    }
}
