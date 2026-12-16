using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Trigger
{
    public class EditTriggerModel : CreateTriggerModel
    {
        public required int Id { get; set; }
    }
}
