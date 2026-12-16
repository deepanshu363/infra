using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Provision
{
    public class ActionByServerIds
    {
        [MinLength(1)]
        public required int[] ServerIds { get; set; }
    }
}
