using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Signing
{
    public class SigningTypeDto : Dto<int>
    {
        public int Id { get; set; }
        public string Name { get; set; }
        public string Description { get; set; }
        public string HostedOn { get; set; }
        public bool FileDifference { get; set; }
        public string ServiceName { get; set; }
        public int ServiceId { get; set; }

        public override int Identity() => Id;

        public static SigningTypeDto Create(SigningType type, SigningService service) =>
            new SigningTypeDto
            {
                Id = type.Id,
                Name = type.Name,
                Description = type.Description,
                HostedOn = type.HostedOn,
                FileDifference = type.FileDifference,
                ServiceName = service.Name,
                ServiceId = service.Id,
            };
    }
}
