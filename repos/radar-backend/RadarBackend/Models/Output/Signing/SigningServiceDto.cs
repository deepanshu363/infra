using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Signing
{
    public class SigningServiceDto : Dto<int>
    {
        public int Id { get; set; }
        public string Name { get; set; }
        public string Url { get; set; }
        public string Description { get; set; }
        public bool IsCloud { get; set; }

        public override int Identity() => Id;

        public static SigningServiceDto Create(SigningService service) =>
            new SigningServiceDto
            {
                Id = service.Id,
                Name = service.Name,
                Url = service.Url,
                Description = service.Description,
                IsCloud = service.IsCloud,
            };
    }
}
