export default function Login({ onLogin }) {
  const handleSubmit = (event) => {
    event.preventDefault();
  };

  return (
    <main>
      <h1>Login</h1>
      <form onSubmit={handleSubmit}>
        <button type="button" onClick={onLogin}>Continue</button>
      </form>
    </main>
  );
}
