using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Build
{
    /// <summary>
    /// Class to store a Whitelist status
    /// </summary>
    public class WhitelistingStatusModel
    {
        public required int BuildRecordID { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string WhitelistingStatus { get; set; }
    }
}
