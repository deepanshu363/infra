namespace RadarBackend.Exceptions.impl
{
    public class InvalidServerStatusException : BadRequestException
    {
        public InvalidServerStatusException(string status)
            : base(
                status == "none"
                    ? "There is no server provisioned for the selected product."
                    : $"The operation cannot be completed because the server is at status '{status}'."
            ) { }
    }
}
