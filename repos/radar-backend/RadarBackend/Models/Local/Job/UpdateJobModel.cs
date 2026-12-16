using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Job
{
    public class UpdateJobModel : CreateJobModel
    {
        public required int Id { get; set; }
    }
}
