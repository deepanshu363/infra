using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Build
{
    public class BuildNoteModel
    {
        public required int BuildRecordId { get; set; }
        public required string Note { get; set; }
    }
}
