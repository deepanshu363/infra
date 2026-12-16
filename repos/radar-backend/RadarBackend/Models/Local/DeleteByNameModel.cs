using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local
{
    public class DeleteByNameModel
    {
        [Required(AllowEmptyStrings = false)]
        public required string Name { get; set; }
    }
}
