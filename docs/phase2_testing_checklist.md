Sarthi Phase 2 — Testing Checklist

1. Multilingual Testing

- [x] Test English input and response
- [x] Test Hindi input and response
- [x] Test Bengali input and response
- [x] Verify responses use the selected language
- [x] Check whether responses are simple and understandable

2. Conversation Context

- [x] Test a normal conversation
- [x] Ask a follow-up question
- [x] Verify previous messages are remembered
- [x] Verify conversation_id is maintained
- [x] Check whether context resets for a new conversation

3. AI Response Quality

- [x] Responses are patient and polite
- [x] Responses are elderly-friendly
- [x] Instructions are simple and step-by-step
- [x] AI asks for clarification when necessary
- [x] Repeated questions are handled properly

4. Error Handling

- [ ] Empty message
- [ ] Invalid request
- [ ] Backend unavailable
- [ ] Gemini API failure
- [ ] Unexpected AI response

5. Android Integration

- [ ] AI responses appear correctly
- [ ] Loading indicator works
- [ ] Error messages are understandable
- [ ] Language selection works
- [ ] Conversation history is maintained

6. Documentation

- [x] Update README
- [ ] Document API contract
- [ ] Document setup instructions
- [ ] Prepare testing report