namespace RadarBackend.Exceptions.impl
{
    public class RestrictedGroupException : BadRequestException
    {
        public RestrictedGroupException(int id)
            : base($"The group with id '{id}' is restricted and cannot be edited.") { }
    }
}
