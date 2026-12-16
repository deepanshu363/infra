using RadarBackend.Models.Local.Security;

namespace RadarBackend.Services
{
    public interface ITokenService
    {
        JsonWebToken GetToken(int id, string name, bool nonExpiring = false);
        JsonWebToken GetToken(int id, string name, string uid);
    }
}
