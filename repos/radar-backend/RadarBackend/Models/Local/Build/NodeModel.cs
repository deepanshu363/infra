using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Build
{
    public class NodeModel
    {
        public required int BuildRecordID { get; set; }

        [Required(AllowEmptyStrings = false)]
        [MaxLength(255)]
        public required string NodeName { get; set; }
        public string? JobGuid { get; set; }

        [MaxLength(50)]
        public string? NodeLabel { get; set; }
        public int NodeId { get; set; }

        [MaxLength(50)]
        public string? GuestNodeLabel { get; set; }

        [MaxLength(255)]
        public string? GuestImage { get; set; }
    }
}
