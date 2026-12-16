using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local
{
    public class DeleteByKeyModel
    {
        [Required(AllowEmptyStrings = false)]
        public required string Key { get; set; }
    }
}
