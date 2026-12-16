namespace RadarBackend.Models.Output.Bom
{
    public abstract class PathNormalizer<T> : Dto<T>
    {
        protected static string NormalizePath(string path)
        {
            if (string.IsNullOrWhiteSpace(path))
            {
                return string.Empty;
            }
            if (path.StartsWith("/"))
            {
                path = path.TrimStart('/');
            }
            if (path.EndsWith(".git"))
            {
                path = path.Substring(0, path.Length - 4);
            }
            return path;
        }
    }
}
